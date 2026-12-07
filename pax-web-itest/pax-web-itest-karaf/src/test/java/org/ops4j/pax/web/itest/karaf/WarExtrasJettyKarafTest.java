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

import org.junit.Test;
import org.ops4j.pax.exam.Configuration;
import org.ops4j.pax.exam.Option;
import org.ops4j.pax.exam.karaf.options.KarafDistributionConfigurationFilePutOption;
import org.ops4j.pax.exam.karaf.options.KarafDistributionConfigurationFileReplacementOption;

import static org.ops4j.pax.exam.OptionUtils.combine;
import static org.ops4j.pax.exam.karaf.options.KarafDistributionOption.features;

/**
 * External Jetty XML configuration that uses classes from the bundles of {@code pax-web-jetty} and
 * {@code pax-web-jetty-extras} features which are not used by pax-web-jetty itself (Jetty client, OpenID, JNDI,
 * proxy, EE10 filters, ...). The classes are loaded by pax-web-jetty bundle, so it has to import their packages.
 */
public class WarExtrasJettyKarafTest extends WarBaseKarafTest {

	@Configuration
	public Option[] configuration() {
		Option[] basicOptions = combine(jettyConfig(), jspConfig(),
				features(paxWebFeatures, "pax-web-jetty-extras"));
		KarafDistributionConfigurationFileReplacementOption config
				= new KarafDistributionConfigurationFileReplacementOption("etc/extras-jetty.xml",
				new File("target/test-classes/etc/extras-jetty.xml"));
		KarafDistributionConfigurationFilePutOption pid1
				= new KarafDistributionConfigurationFilePutOption("etc/org.ops4j.pax.web.cfg",
				"org.ops4j.pax.web.config.files", "etc/extras-jetty.xml");
		KarafDistributionConfigurationFilePutOption pid2
				= new KarafDistributionConfigurationFilePutOption("etc/org.ops4j.pax.web.cfg",
				"org.osgi.service.http.enabled", "true");
		KarafDistributionConfigurationFilePutOption pid3
				= new KarafDistributionConfigurationFilePutOption("etc/org.ops4j.pax.web.cfg",
				"org.osgi.service.http.port", "8181");
		return combine(basicOptions, config, pid1, pid2, pid3);
	}

	@Test
	public void testExternalConfigurationProcessed() throws Exception {
		// the header is added by the handler configured at the end of etc/extras-jetty.xml, after all the classes
		// from the tested packages were loaded
		createTestClientForKaraf()
				.withResponseHeaderAssertion("Entire external Jetty configuration should be processed",
						headers -> headers.anyMatch(header -> header.getKey().equals("X-Pax-Web-Extras")
								&& header.getValue().equals("configured")))
				.doGETandExecuteTest("http://127.0.0.1:8181/war/wc");
	}

}
