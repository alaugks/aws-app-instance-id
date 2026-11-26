// SPDX-License-Identifier: Apache-2.0

package io.github.alaugks.aws.app.instance.id.service;

import io.github.alaugks.aws.app.instance.id.AWSInstanceIdException;
import io.github.alaugks.aws.app.instance.id.InstanceServiceInterface;
import java.util.Objects;

/**
 * {@link InstanceServiceInterface} that reads the instance ID from an environment variable,
 * e.g. the pod UID on Amazon Elastic Kubernetes Service (EKS).
 */
public class EnvVarInstanceService implements InstanceServiceInterface {

	/** Name of the environment variable, used in the error message. */
	private final String envName;


	private EnvVarInstanceService(Builder builder) {
		this.envName = builder.envName;
	}

	/**
	 * Creates a new {@link Builder}.
	 *
	 * @param envName the name of the environment variable to read the instance ID from
	 * @return a new builder
	 */
	public static Builder builder(String envName) {
		return new Builder(envName);
	}

	/**
	 * Returns the value of the environment variable.
	 *
	 * @return the instance ID
	 * @throws AWSInstanceIdException if the environment variable is not set or blank
	 */
	@Override
	public String instanceId() {
		String value = System.getenv(this.envName);
		if (value == null || value.isBlank()) {
			throw new AWSInstanceIdException("Environment variable \"" + this.envName + "\" is not set");
		}
		return value;
	}

	/**
	 * Builder for {@link EnvVarInstanceService}.
	 */
	public static class Builder {

		private final String envName;

		private Builder(String envName) {
			// Do not fail on null here: an empty name makes instanceId() throw an AWSInstanceIdException
			// (instead of a NullPointerException), which triggers the fallback.
			this.envName = Objects.requireNonNullElse(envName, "");
		}

		/**
		 * Builds the {@link EnvVarInstanceService}.
		 *
		 * @return the service
		 */
		public EnvVarInstanceService build() {
			return new EnvVarInstanceService(this);
		}
	}
}
