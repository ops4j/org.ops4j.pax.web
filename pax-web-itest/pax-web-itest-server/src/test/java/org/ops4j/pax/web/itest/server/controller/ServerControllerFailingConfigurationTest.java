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
package org.ops4j.pax.web.itest.server.controller;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.ops4j.pax.web.itest.server.MultiContainerTestSupport;
import org.ops4j.pax.web.itest.server.Runtime;
import org.ops4j.pax.web.itest.server.support.Utils;
import org.ops4j.pax.web.service.PaxWebConfig;
import org.ops4j.pax.web.service.spi.ServerController;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.Assert.fail;
import static org.ops4j.pax.web.itest.server.support.Utils.httpGET;

/**
 * These tests show what happens when external, server-specific configuration file can't be processed - with and
 * without {@link PaxWebConfig#PID_CFG_SERVER_CONFIGURATION_FAIL_ON_ERROR}.
 */
@RunWith(Parameterized.class)
public class ServerControllerFailingConfigurationTest extends MultiContainerTestSupport {

	@Override
	public void initAll() throws Exception {
		configurePort();
	}

	@Test
	public void failingConfigurationIsSkippedByDefault() throws Exception {
		ServerController controller = Utils.createServerController(properties -> {
			properties.put(PaxWebConfig.PID_CFG_SERVER_CONFIGURATION_FILES, failingConfiguration());
		}, port, runtime, getClass().getClassLoader());

		if (runtime == Runtime.UNDERTOW) {
			// Undertow is never started when its XML configuration can't be parsed
			try {
				controller.configure();
				fail("Undertow should not be configured using " + failingConfiguration());
			} catch (Exception expected) {
			}
			return;
		}

		// Jetty and Tomcat log a warning and are started without the configuration from the file
		controller.configure();
		controller.start();

		assertThat(httpGET(port, "/"), containsString("HTTP/1.1 404"));

		controller.stop();
	}

	@Test
	public void failingConfigurationPreventsStartWithFailOnError() throws Exception {
		ServerController controller = Utils.createServerController(properties -> {
			properties.put(PaxWebConfig.PID_CFG_SERVER_CONFIGURATION_FILES, failingConfiguration());
			properties.put(PaxWebConfig.PID_CFG_SERVER_CONFIGURATION_FAIL_ON_ERROR, "true");
		}, port, runtime, getClass().getClassLoader());

		try {
			controller.configure();
			fail("The server should not be configured using " + failingConfiguration());
		} catch (Exception expected) {
			if (runtime != Runtime.UNDERTOW) {
				assertThat(expected.getMessage(), containsString("Problem parsing"));
				assertThat(expected.getMessage(), containsString(failingConfigurationName()));
			}
		}
	}

	@Test
	public void missingConfigurationAlwaysPreventsStart() throws Exception {
		// no PaxWebConfig.PID_CFG_SERVER_CONFIGURATION_FAIL_ON_ERROR
		try {
			Utils.createServerController(properties -> {
				properties.put(PaxWebConfig.PID_CFG_SERVER_CONFIGURATION_FILES, "target/test-classes/no-such-file.xml");
			}, port, runtime, getClass().getClassLoader());
			fail("The configuration should not be created with missing external configuration file");
		} catch (IllegalArgumentException expected) {
			assertThat(expected.getMessage(), containsString("no-such-file.xml is not available"));
		}
	}

	private String failingConfiguration() {
		return "target/test-classes/" + failingConfigurationName();
	}

	private String failingConfigurationName() {
		switch (runtime) {
			case JETTY:
				return "jetty-server-failing.xml";
			case TOMCAT:
				return "tomcat-server-failing.xml";
			case UNDERTOW:
				return "undertow-server-failing.xml";
			default:
				throw new IllegalArgumentException("Not supported: " + runtime);
		}
	}

}
