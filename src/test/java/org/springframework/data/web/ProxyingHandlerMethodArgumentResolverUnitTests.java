/*
 * Copyright 2017-2024 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.springframework.data.web;

import static org.assertj.core.api.Assertions.*;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.core.SpringProperties;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.data.projection.TargetAware;
import org.springframework.data.web.ProjectingJackson2HttpMessageConverterUnitTests.SampleInterface;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;

/**
 * Unit tests for {@link ProxyingHandlerMethodArgumentResolver}.
 *
 * @author Oliver Gierke
 * @soundtrack Karlijn Langendijk & Sönke Meinen - Englishman In New York (Sting,
 *             https://www.youtube.com/watch?v=O7LZsqrnaaA)
 */
public class ProxyingHandlerMethodArgumentResolverUnitTests {

	ProxyingHandlerMethodArgumentResolver resolver = new ProxyingHandlerMethodArgumentResolver(
			() -> new DefaultConversionService(), true);

	@Test // DATACMNS-776
	void supportAnnotatedInterface() throws Exception {

		var method = Controller.class.getMethod("with", AnnotatedInterface.class);
		var parameter = new MethodParameter(method, 0);

		assertThat(resolver.supportsParameter(parameter)).isTrue();
	}

	@Test // DATACMNS-776
	void supportsUnannotatedInterfaceFromUserPackage() throws Exception {

		var method = Controller.class.getMethod("with", SampleInterface.class);
		var parameter = new MethodParameter(method, 0);

		assertThat(resolver.supportsParameter(parameter)).isTrue();
	}

	@Test // DATACMNS-776
	void doesNotSupportUnannotatedInterfaceFromSpringNamespace() throws Exception {

		var method = Controller.class.getMethod("with", UnannotatedInterface.class);
		var parameter = new MethodParameter(method, 0);

		assertThat(resolver.supportsParameter(parameter)).isFalse();
	}

	@Test // DATACMNS-776
	void doesNotSupportCoreJavaType() throws Exception {

		var method = Controller.class.getMethod("with", List.class);
		var parameter = new MethodParameter(method, 0);

		assertThat(resolver.supportsParameter(parameter)).isFalse();
	}

	@Test // GH-3495
	void limitsCollectionSizeWhenBindingPayload() throws Exception {

		Map<?, ?> target = bindCollectionPayload(resolver, "names[5000]");

		assertThat((Collection<?>) target.get("names")).isNullOrEmpty();
	}

	@Test // GH-3495
	void bindsCollectionWithinDefaultLimit() throws Exception {

		Map<?, ?> target = bindCollectionPayload(resolver, "names[1023]");

		assertThat((Collection<?>) target.get("names")).hasSize(1024);
	}

	@Test // GH-3495
	void considersConfiguredCollectionSizeLimit() throws Exception {

		SpringProperties.setProperty(ProxyingHandlerMethodArgumentResolver.COLLECTION_SIZE_LIMIT_PARAM, "16");

		try {

			var customResolver = new ProxyingHandlerMethodArgumentResolver(() -> new DefaultConversionService(), true);

			assertThat((Collection<?>) bindCollectionPayload(customResolver, "names[15]").get("names")).hasSize(16);
			assertThat((Collection<?>) bindCollectionPayload(customResolver, "names[16]").get("names")).isNullOrEmpty();
		} finally {
			SpringProperties.setProperty(ProxyingHandlerMethodArgumentResolver.COLLECTION_SIZE_LIMIT_PARAM, null);
		}
	}

	private static Map<?, ?> bindCollectionPayload(ProxyingHandlerMethodArgumentResolver resolver, String parameterName)
			throws Exception {

		var method = Controller.class.getMethod("with", CollectionPayload.class);
		var parameter = new MethodParameter(method, 0);

		var request = new MockHttpServletRequest();
		request.addParameter(parameterName, "Spring");

		Object result = resolver.createAttribute("payload", parameter, null, new ServletWebRequest(request));

		assertThat(result).isInstanceOf(CollectionPayload.class).isInstanceOf(TargetAware.class);

		return (Map<?, ?>) ((TargetAware) result).getTarget();
	}

	@ProjectedPayload
	interface AnnotatedInterface {}

	@ProjectedPayload
	interface CollectionPayload {
		List<String> getNames();
	}

	interface UnannotatedInterface {}

	interface Controller {

		void with(AnnotatedInterface param);

		void with(UnannotatedInterface param);

		void with(SampleInterface param);

		void with(List<Object> param);

		void with(CollectionPayload param);
	}
}
