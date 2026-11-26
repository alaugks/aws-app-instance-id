// SPDX-License-Identifier: Apache-2.0

package io.github.alaugks.aws.app.instance.id.service;

import io.github.alaugks.aws.app.instance.id.AWSInstanceIdException;
import io.github.alaugks.aws.app.instance.id.InstanceService;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The environment variables are set by the Surefire configuration in the pom.xml. */
class EnvVarInstanceServiceTest {

	@Test
	void test_instanceId_shouldReturnValue_whenVariableIsSet() {
		EnvVarInstanceService service = EnvVarInstanceService.builder("TEST_INSTANCE_ID").build();

		assertThat(service.instanceId()).isEqualTo("275ecb36-5aa8-4c2a-9c47-d8bb681b9aff");
	}

	@ParameterizedTest
	@ValueSource(strings = {"TEST_UNSET_VARIABLE", "TEST_EMPTY_VARIABLE"})
	void test_instanceId_shouldThrow_whenVariableIsNotSetOrEmpty(String environmentVariable) {
		EnvVarInstanceService service = EnvVarInstanceService.builder(environmentVariable).build();

		assertThatThrownBy(service::instanceId)
			.isInstanceOf(AWSInstanceIdException.class)
			.hasMessage("Environment variable \"" + environmentVariable + "\" is not set");
	}

	@ParameterizedTest
	@ValueSource(strings = {"TEST_UNSET_VARIABLE", "TEST_EMPTY_VARIABLE"})
	void test_instanceId_shouldUseFallback_whenVariableIsNotSetOrEmpty(String environmentVariable) {
		InstanceService instanceService = InstanceService
			.builder(EnvVarInstanceService.builder(environmentVariable).build())
			.fallback(e -> "fallback-id")
			.build();

		assertThat(instanceService.instanceId()).isEqualTo("fallback-id");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = " ")
	void test_instanceId_shouldThrowOnlyAWSInstanceIdException_whenVariableNameIsNullOrBlank(String envName) {
		assertThatCode(() -> EnvVarInstanceService.builder(envName).build()).doesNotThrowAnyException();

		EnvVarInstanceService service = EnvVarInstanceService.builder(envName).build();

		assertThatThrownBy(service::instanceId)
			.isInstanceOf(AWSInstanceIdException.class)
			.hasMessage("Environment variable \"" + Objects.requireNonNullElse(envName, "") + "\" is not set");
	}
}
