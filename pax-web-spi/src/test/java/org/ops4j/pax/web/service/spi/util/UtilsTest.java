/*
 * Copyright 2020 OPS4J.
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
package org.ops4j.pax.web.service.spi.util;

import org.junit.jupiter.api.Test;
import org.ops4j.pax.web.service.PaxWebConstants;
import org.osgi.framework.Bundle;
import org.osgi.framework.BundleContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class UtilsTest {

	@Test
	public void substitution() {
		assertThat(Utils.resolve("${java.home}")).isNotEqualTo("${java.home}");
	}

	@Test
	public void jettyWebSocketBundleIsSelectedByPaxWebBundle() {
		// Jetty bundles for both Jakarta EE versions are installed, but only one pax-web-jetty bundle
		Bundle ee10 = bundle("org.eclipse.jetty.ee10.websocket.jakarta.server");
		Bundle ee11 = bundle("org.eclipse.jetty.ee11.websocket.jakarta.server");

		Bundle found = Utils.getJettyWebSocketBundle(framework(ee11, ee10, bundle("org.ops4j.pax.web.pax-web-jetty")));
		assertThat(found).isSameAs(ee10);
		assertThat(Utils.getJettyWebSocketSCIClass(found)).isEqualTo(PaxWebConstants.DEFAULT_WEBSOCKET_JETTY_SCI_CLASS);

		found = Utils.getJettyWebSocketBundle(framework(ee11, ee10, bundle("org.ops4j.pax.web.pax-web-jetty-ee11")));
		assertThat(found).isSameAs(ee11);
		assertThat(Utils.getJettyWebSocketSCIClass(found)).isEqualTo(PaxWebConstants.DEFAULT_WEBSOCKET_JETTY_EE11_SCI_CLASS);

		// WebSocket bundle not related to the used pax-web-jetty bundle is not enough
		assertThat(Utils.getJettyWebSocketBundle(framework(ee11, bundle("org.ops4j.pax.web.pax-web-jetty")))).isNull();
		assertThat(Utils.getJettyWebSocketBundle(framework(ee10, bundle("org.ops4j.pax.web.pax-web-jetty-ee11")))).isNull();
	}

	private static Bundle bundle(String symbolicName) {
		Bundle bundle = mock(Bundle.class);
		when(bundle.getSymbolicName()).thenReturn(symbolicName);
		return bundle;
	}

	private static Bundle framework(Bundle... bundles) {
		Bundle bundle = mock(Bundle.class);
		BundleContext context = mock(BundleContext.class);
		when(bundle.getBundleContext()).thenReturn(context);
		when(context.getBundles()).thenReturn(bundles);
		return bundle;
	}

}
