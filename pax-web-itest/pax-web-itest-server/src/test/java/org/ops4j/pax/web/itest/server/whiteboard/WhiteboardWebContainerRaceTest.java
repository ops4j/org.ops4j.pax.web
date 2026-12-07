/*
 * Copyright 2026 OPS4J.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.ops4j.pax.web.itest.server.whiteboard;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import jakarta.servlet.Servlet;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.ops4j.pax.web.extender.whiteboard.internal.WhiteboardExtenderContext;
import org.ops4j.pax.web.extender.whiteboard.internal.tracker.ServletTracker;
import org.ops4j.pax.web.itest.server.MultiContainerTestSupport;
import org.ops4j.pax.web.itest.server.support.Utils;
import org.ops4j.pax.web.service.WebContainer;
import org.ops4j.pax.web.service.spi.model.OsgiContextModel;
import org.ops4j.pax.web.service.spi.model.elements.ServletModel;
import org.osgi.framework.Bundle;
import org.osgi.framework.Filter;
import org.osgi.framework.ServiceReference;
import org.osgi.util.tracker.ServiceTrackerCustomizer;

import static org.hamcrest.CoreMatchers.endsWith;
import static org.hamcrest.CoreMatchers.startsWith;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.when;
import static org.ops4j.pax.web.itest.server.support.Utils.httpGET;

/**
 * Whiteboard elements may be registered by any thread at the time when pax-web-extender-whiteboard gets the
 * {@link WebContainer} in its own thread.
 */
@RunWith(Parameterized.class)
public class WhiteboardWebContainerRaceTest extends MultiContainerTestSupport {

	/**
	 * A servlet for the "default" context is tracked in two steps - its contexts are resolved and then it's added
	 * to the Whiteboard application of its bundle. This test adds the {@link WebContainer} between these steps:
	 * the contexts are resolved when the "default" context is not available yet and the servlet is added
	 * after the elements known at the time of adding the {@link WebContainer} were checked again.
	 */
	@Test
	public void servletTrackedWhenWebContainerIsAdded() throws Exception {
		// replace the extender created in initAll() with an extender which doesn't have the WebContainer yet
		whiteboardExtender.shutdown();
		when(whiteboardBundleContext.getServiceReferences(WebContainer.class.getName(), null)).thenReturn(null);

		CountDownLatch contextsResolved = new CountDownLatch(1);
		CountDownLatch webContainerAdded = new CountDownLatch(1);
		AtomicBoolean firstResolution = new AtomicBoolean(true);

		whiteboardExtender = new WhiteboardExtenderContext(whiteboardBundleContext, true) {
			@Override
			public List<OsgiContextModel> resolveContexts(Bundle bundle, Filter selector) {
				List<OsgiContextModel> contexts = super.resolveContexts(bundle, selector);
				if (firstResolution.compareAndSet(true, false)) {
					// the tracker has resolved the contexts and waits (without any lock) before adding the element
					contextsResolved.countDown();
					try {
						assertTrue(webContainerAdded.await(10, TimeUnit.SECONDS));
					} catch (InterruptedException e) {
						Thread.currentThread().interrupt();
					}
				}
				return contexts;
			}
		};
		ServiceTrackerCustomizer<Servlet, ServletModel> servletCustomizer
				= getCustomizer(ServletTracker.createTracker(whiteboardExtender, whiteboardBundleContext));

		Bundle sample1 = mockBundle("sample1");
		ServiceReference<Servlet> servletRef = mockServletReference(sample1, "servlet1",
				() -> new Utils.MyIdServlet("1"), 0L, 0, "/s");

		AtomicReference<ServletModel> model = new AtomicReference<>();
		AtomicReference<Throwable> problem = new AtomicReference<>();
		Thread registration = new Thread(() -> {
			try {
				model.set(servletCustomizer.addingService(servletRef));
			} catch (Throwable t) {
				problem.set(t);
			}
		}, "servlet-registration");
		registration.start();

		// the servlet has no contexts, because there's no WebContainer (and no "default" context) yet
		assertTrue(contextsResolved.await(10, TimeUnit.SECONDS));

		// WebContainer is added and "default" context is available, but the servlet is not known to the extender yet
		whiteboardExtender.webContainerChanged(null, containerRef);
		assertThat(httpGET(port, "/s"), startsWith("HTTP/1.1 404"));

		// the servlet is added now
		webContainerAdded.countDown();
		registration.join(10000);
		assertFalse(registration.isAlive());
		assertNull(problem.get());

		assertThat(httpGET(port, "/s"), endsWith("S(1)"));

		servletCustomizer.removedService(servletRef, model.get());
		assertThat(httpGET(port, "/s"), startsWith("HTTP/1.1 404"));
	}

}
