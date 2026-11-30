/*
 * Copyright 2013-2021 the original author or authors.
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

package org.springframework.cloud.sleuth.brave.bridge;

import java.util.LinkedHashMap;
import java.util.Map;

import brave.propagation.Propagation;
import brave.propagation.TraceContextOrSamplingFlags;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.cloud.sleuth.BaggageInScope;
import org.springframework.cloud.sleuth.TraceContext;

import static java.util.Collections.emptyList;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Karan Kumar
 */
class BraveBaggageManagerTests {

	private static final String TRACEPARENT = "00-ff000000000000000000000000000041-ff00000000000041-01";

	private static final Propagation.Getter<Map<String, String>, String> GETTER = Map::get;

	private final BraveBaggageManager braveBaggageManager = new BraveBaggageManager();

	@BeforeEach
	void setup() {
		this.braveBaggageManager.close();
	}

	@AfterEach
	void cleanup() {
		this.braveBaggageManager.close();
	}

	@Test
	void should_reuse_the_baggage_registered_for_a_name() {
		assertThat(this.braveBaggageManager.createBaggage("foo"))
				.isSameAs(this.braveBaggageManager.createBaggage("foo"));
	}

	@Test
	void should_stop_retaining_baggage_once_the_cache_limit_is_reached() {
		for (int i = 0; i < BraveBaggageManager.MAX_CACHE_SIZE; i++) {
			this.braveBaggageManager.createBaggage("field-" + i);
		}

		BaggageInScope first = this.braveBaggageManager.createBaggage("overflow");
		BaggageInScope second = this.braveBaggageManager.createBaggage("overflow");

		assertThat(first).isNotSameAs(second);
		assertThat(first.name()).isEqualTo("overflow");
		assertThat(second.name()).isEqualTo("overflow");
	}

	@Test
	void should_extract_remote_baggage_once_the_cache_limit_is_reached() {
		for (int i = 0; i < BraveBaggageManager.MAX_CACHE_SIZE; i++) {
			this.braveBaggageManager.createBaggage("field-" + i);
		}
		W3CPropagation propagation = new W3CPropagation(this.braveBaggageManager, emptyList());
		Map<String, String> carrier = new LinkedHashMap<>();
		carrier.put("traceparent", TRACEPARENT);
		carrier.put("baggage", "mybaggage=mybaggagevalue");

		TraceContextOrSamplingFlags extracted = propagation.extractor(GETTER).extract(carrier);

		TraceContext context = BraveTraceContext.fromBrave(extracted.context());
		assertThat(this.braveBaggageManager.getBaggage(context, "mybaggage").get(context)).isEqualTo("mybaggagevalue");
	}

}
