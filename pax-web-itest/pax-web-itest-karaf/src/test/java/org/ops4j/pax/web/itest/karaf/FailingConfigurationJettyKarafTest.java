/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or
 * implied.
 *
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.ops4j.pax.web.itest.karaf;

import java.io.File;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.ops4j.pax.exam.Configuration;
import org.ops4j.pax.exam.Option;
import org.ops4j.pax.exam.junit.PaxExam;
import org.ops4j.pax.exam.karaf.options.KarafDistributionConfigurationFilePutOption;
import org.ops4j.pax.exam.karaf.options.KarafDistributionConfigurationFileReplacementOption;
import org.ops4j.pax.web.service.http.HttpService;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.ops4j.pax.exam.OptionUtils.combine;

/**
 * With {@code org.ops4j.pax.web.config.failOnError=true}, Jetty is not started when its external XML configuration
 * can't be processed.
 */
@RunWith(PaxExam.class)
public class FailingConfigurationJettyKarafTest extends AbstractKarafTestBase {

	@Configuration
	public Option[] configuration() {
		KarafDistributionConfigurationFileReplacementOption config
				= new KarafDistributionConfigurationFileReplacementOption("etc/failing-jetty.xml",
				new File("target/test-classes/etc/failing-jetty.xml"));
		KarafDistributionConfigurationFilePutOption pid1
				= new KarafDistributionConfigurationFilePutOption("etc/org.ops4j.pax.web.cfg",
				"org.ops4j.pax.web.config.files", "etc/failing-jetty.xml");
		KarafDistributionConfigurationFilePutOption pid2
				= new KarafDistributionConfigurationFilePutOption("etc/org.ops4j.pax.web.cfg",
				"org.ops4j.pax.web.config.failOnError", "true");
		KarafDistributionConfigurationFilePutOption pid3
				= new KarafDistributionConfigurationFilePutOption("etc/org.ops4j.pax.web.cfg",
				"org.osgi.service.http.enabled", "true");
		KarafDistributionConfigurationFilePutOption pid4
				= new KarafDistributionConfigurationFilePutOption("etc/org.ops4j.pax.web.cfg",
				"org.osgi.service.http.port", "8181");
		return combine(jettyConfig(), config, pid1, pid2, pid3, pid4);
	}

	@Test
	public void jettyIsNotStarted() throws Exception {
		// pax-web-runtime logs the problem after its configuration thread tried to configure the server
		File log = new File(System.getProperty("karaf.data"), "log/karaf.log");
		boolean reported = false;
		for (int i = 0; i < 60 && !reported; i++) {
			String content = new String(Files.readAllBytes(log.toPath()), StandardCharsets.UTF_8);
			reported = content.contains("Unable to start Pax Web server: Problem parsing")
					&& content.contains("etc/failing-jetty.xml");
			if (!reported) {
				Thread.sleep(500);
			}
		}
		assertTrue("Problem with external Jetty configuration should be reported", reported);

		assertNull("HttpService should not be registered", context.getServiceReference(HttpService.class));
		try (Socket socket = new Socket()) {
			socket.connect(new InetSocketAddress("127.0.0.1", 8181), 2000);
			fail("Jetty should not listen on port 8181");
		} catch (ConnectException expected) {
		}
	}

}
