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

import org.ops4j.pax.exam.Configuration;
import org.ops4j.pax.exam.Option;
import org.ops4j.pax.exam.karaf.options.KarafDistributionConfigurationFilePutOption;
import org.ops4j.pax.exam.karaf.options.KarafDistributionConfigurationFileReplacementOption;

import static org.ops4j.pax.exam.OptionUtils.combine;
import static org.ops4j.pax.exam.karaf.options.KarafDistributionOption.features;

/**
 * Jetty 12.1 {@code org.eclipse.jetty.compression.server.CompressionHandler} configured with external Jetty XML
 * files shaped like {@code JETTY_HOME/etc/jetty-compression.xml} and
 * {@code JETTY_HOME/etc/jetty-compression-gzip.xml}. The classes named in these files are loaded by pax-web-jetty
 * bundle and come from the Jetty compression bundles of {@code pax-web-jetty-extras} feature.
 */
public class WarCompressionJettyKarafTest extends WarBaseKarafTest {

	@Configuration
	public Option[] configuration() {
		Option[] basicOptions = combine(jettyConfig(), jspConfig(),
				features(paxWebFeatures, "pax-web-jetty-extras"));
		KarafDistributionConfigurationFileReplacementOption config1
				= new KarafDistributionConfigurationFileReplacementOption("etc/compression-jetty.xml",
				new File("target/test-classes/etc/compression-jetty.xml"));
		KarafDistributionConfigurationFileReplacementOption config2
				= new KarafDistributionConfigurationFileReplacementOption("etc/compression-gzip-jetty.xml",
				new File("target/test-classes/etc/compression-gzip-jetty.xml"));
		// two files processed in order - the 2nd one references the handler created in the 1st one
		KarafDistributionConfigurationFilePutOption pid1
				= new KarafDistributionConfigurationFilePutOption("etc/org.ops4j.pax.web.cfg",
				"org.ops4j.pax.web.config.files", "etc/compression-jetty.xml, etc/compression-gzip-jetty.xml");
		KarafDistributionConfigurationFilePutOption pid2
				= new KarafDistributionConfigurationFilePutOption("etc/org.ops4j.pax.web.cfg",
				"org.osgi.service.http.enabled", "true");
		KarafDistributionConfigurationFilePutOption pid3
				= new KarafDistributionConfigurationFilePutOption("etc/org.ops4j.pax.web.cfg",
				"org.osgi.service.http.port", "8181");
		return combine(basicOptions, config1, config2, pid1, pid2, pid3);
	}

	@Override
	protected boolean gzipEncodingEnabled() {
		return true;
	}

}
