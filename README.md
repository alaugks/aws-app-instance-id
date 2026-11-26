# App Instance ID for AWS

This package provides a unique instance ID for applications running on AWS Elastic Beanstalk or Amazon ECS on AWS Fargate, or from an environment variable (e.g. on Amazon EKS), e.g. to tell the instances of a horizontally scaled application apart in logs, caches or job locks.

[![Quality gate status](https://sonarcloud.io/api/project_badges/measure?project=alaugks_aws-app-instance-id&metric=alert_status&token=c69bd624e8f32e3588f05b73f3f624878fa05932)](https://sonarcloud.io/summary/overall?id=alaugks_aws-app-instance-id)
[![Maven Central](https://img.shields.io/maven-central/v/io.github.alaugks/aws-app-instance-id.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/io.github.alaugks/aws-app-instance-id)

## Table of Contents

- [How it works](#how-it-works)
- [Dependency](#dependency)
  - [Maven](#maven)
  - [Gradle](#gradle)
- [Implementations](#implementations)
  - [BeanstalkInstanceService](#beanstalkinstanceservice)
    - [Usage](#usage)
  - [FargateInstanceService](#fargateinstanceservice)
    - [Usage](#usage-1)
  - [EnvVarInstanceService](#envvarinstanceservice)
    - [Usage](#usage-2)
  - [MockInstanceService](#mockinstanceservice)
- [InstanceService](#instanceservice)
  - [Working with the Instance ID](#working-with-the-instance-id)
  - [Error Handling and Fallback](#error-handling-and-fallback)
- [InstanceService in Spring Configuration](#instanceservice-in-spring-configuration)
- [Related Articles](#related-articles)
- [License](#license)

## How it works

An instance service determines the instance ID for the platform the application runs on. `InstanceService` wraps an instance service, optionally lets you work with the determined ID (e.g. to log it) and optionally replaces the ID with a fallback if it cannot be determined.

| Instance service           | Platform                          | Source of the instance ID                              |
|----------------------------|-----------------------------------|--------------------------------------------------------|
| `BeanstalkInstanceService` | AWS Elastic Beanstalk             | EC2 Instance Metadata Service (IMDSv2)                 |
| `FargateInstanceService`   | Amazon ECS on AWS Fargate         | ECS Task Metadata Endpoint (task ID)                    |
| `EnvVarInstanceService`    | Any, e.g. Amazon EKS              | Environment variable                                   |
| `MockInstanceService`      | Local development and tests       | Configured value                                       |

## Dependency

### Maven

```xml
<dependency>
    <groupId>io.github.alaugks</groupId>
    <artifactId>aws-app-instance-id</artifactId>
    <version>0.3.0</version>
</dependency>
```

### Gradle

```text
implementation group: 'io.github.alaugks', name: 'aws-app-instance-id', version: '0.3.0'
```

## Implementations

### BeanstalkInstanceService

Retrieves the instance ID via the EC2 Instance Metadata Service (IMDSv2). Elastic Beanstalk environments run on EC2 instances, so the EC2 Instance Metadata Service documentation applies. The service first requests an IMDSv2 session token (`PUT /latest/api/token`) and then reads `GET /latest/meta-data/instance-id` with that token. A response with a status other than `200` is treated as an error.

Created via `BeanstalkInstanceService.builder()`. The requests to the metadata service have a timeout of 1 second by default.

| Method                      | Default  | Description                                                     |
|-----------------------------|----------|-----------------------------------------------------------------|
| `builder()`                 | —        | Entry point                                                     |
| `timeout(Duration timeout)` | 1 second | Timeout for connecting to and for each response of the service. |
| `build()`                   | —        | Builds the service.                                             |

#### Usage

```java
BeanstalkInstanceService.builder().build();
```

#### AWS documentation

- [Use the Instance Metadata Service to access instance metadata](https://docs.aws.amazon.com/en_us/AWSEC2/latest/UserGuide/configuring-instance-metadata-service.html): IMDSv2 token request and metadata retrieval
- [Access instance metadata for an EC2 instance](https://docs.aws.amazon.com/en_us/AWSEC2/latest/UserGuide/instancedata-data-retrieval.html): retrieval paths, including the `latest` path
- [Configure the Instance Metadata Service options](https://docs.aws.amazon.com/en_us/AWSEC2/latest/UserGuide/configuring-instance-metadata-options.html): IMDSv1/IMDSv2 settings
- [Configuring Amazon EC2 instances using the Elastic Beanstalk console](https://docs.aws.amazon.com/en_us/elasticbeanstalk/latest/dg/using-features.managing.ec2.console.html): IMDS setting of an Elastic Beanstalk environment

### FargateInstanceService

Retrieves the task ID of the ECS task via the [ECS Task Metadata Endpoint version 4](https://docs.aws.amazon.com/en_us/AmazonECS/latest/developerguide/task-metadata-endpoint-v4-fargate.html). Fargate has no EC2 instance ID, the task is the unit that identifies an instance of the application.

ECS sets the environment variable `ECS_CONTAINER_METADATA_URI_V4` in every container. The service reads `GET ${ECS_CONTAINER_METADATA_URI_V4}/task` and returns the last segment of the `TaskARN` (e.g. `0123456789abcdef` from `arn:aws:ecs:eu-central-1:123456789012:task/my-cluster/0123456789abcdef`). A response with a status other than `200` or without `TaskARN` is treated as an error and throws an `AWSInstanceIdException`.

If the environment variable is not set (the application does not run on ECS), an `AWSInstanceIdException` is thrown. Use `MockInstanceService` or the fallback of `InstanceService` for local development.

Created via `FargateInstanceService.builder()`. The request to the metadata endpoint has a timeout of 1 second by default.

| Method                      | Default  | Description                                                              |
|-----------------------------|----------|--------------------------------------------------------------------------|
| `builder()`                 | —        | Entry point                                                              |
| `timeout(Duration timeout)` | 1 second | Timeout for connecting to and for the response of the metadata endpoint. |
| `build()`                   | —        | Builds the service.                                                      |

#### Usage

```java
FargateInstanceService.builder().build();
```

#### AWS documentation

- [Amazon ECS task metadata endpoint version 4 for tasks on Fargate](https://docs.aws.amazon.com/en_us/AmazonECS/latest/developerguide/task-metadata-endpoint-v4-fargate.html): the environment variable `ECS_CONTAINER_METADATA_URI_V4` and the metadata paths, including `/task`
- [Amazon ECS task metadata v4 JSON response for tasks on Fargate](https://docs.aws.amazon.com/en_us/AmazonECS/latest/developerguide/task-metadata-endpoint-v4-fargate-response.html): fields of the response, including `TaskARN`
- [Amazon ECS task metadata v4 examples for tasks on Fargate](https://docs.aws.amazon.com/en_us/AmazonECS/latest/developerguide/task-metadata-endpoint-v4-fargate-examples.html): example JSON response of the `/task` path

### EnvVarInstanceService

Reads the instance ID from an environment variable. Suitable for every platform that provides a unique ID this way.

If the environment variable is not set or blank, or its name is `null` or blank, `instanceId()` throws an `AWSInstanceIdException`. This triggers the [fallback](#error-handling-and-fallback) of `InstanceService`, if one is configured.

Created via `EnvVarInstanceService.builder(String envName)`.

| Method                    | Default | Description                                                                |
|---------------------------|---------|----------------------------------------------------------------------------|
| `builder(String envName)` | —       | Entry point. Name of the environment variable to read the instance ID from. |
| `build()`                 | —       | Builds the service.                                                        |

#### Usage

```java
EnvVarInstanceService.builder("POD_UID").build();
```

#### Example: Amazon EKS

On Amazon Elastic Kubernetes Service (EKS) the pod is the unit that identifies an instance of the application. The EC2 instance ID is not suitable, as several pods can share a node.

Kubernetes does not provide the pod UID as an environment variable by itself, define it in the pod specification via the Downward API:

```yaml
apiVersion: apps/v1
kind: Deployment
spec:
  template:
    spec:
      containers:
        - name: app
          env:
            - name: POD_UID
              valueFrom:
                fieldRef:
                  fieldPath: metadata.uid
```

#### Kubernetes documentation

- [Expose Pod Information to Containers Through Environment Variables](https://kubernetes.io/docs/tasks/inject-data-application/environment-variable-expose-pod-information/): the Downward API in the pod specification
- [Downward API](https://kubernetes.io/docs/concepts/workloads/pods/downward-api/): available fields, including `metadata.uid`

### MockInstanceService

Returns a configurable mock instance ID. Suitable for local development and tests.

```java
MockInstanceService.builder("mock-instance-id").build();
```

## InstanceService

`InstanceService` is the entry point of the library. It is created with one of the instance services above and returns the instance ID via `instanceId()`.

The library has no dependency on Spring and works in any Java application. The Spring configuration below is only an example.

Default configuration without fallback:

```java
InstanceService instanceService = InstanceService
    .builder(
        BeanstalkInstanceService.builder().build()
    )
    .build();

String instanceId = instanceService.instanceId();
```

### Working with the Instance ID

Optionally, a callback can be set via `onInstanceId(Consumer<String>)`. It receives the instance ID each time it was determined successfully, e.g. to log it:

```java
InstanceService instanceService = InstanceService
    .builder(
        BeanstalkInstanceService.builder().build()
    )
    .onInstanceId(id -> log.info("InstanceId: {}", id))
    .build();
```

The callback does not change the instance ID. It is not called when the fallback is used (see below).

### Error Handling and Fallback

The instance services throw an `AWSInstanceIdException` if the instance ID cannot be determined, including when the timeout is exceeded. It is an unchecked exception (`RuntimeException`) and, where available, carries the original error as cause. The library does not log.

Without a fallback the exception is propagated. Optionally, a fallback can be set via `fallback(Function<AWSInstanceIdException, String>)`. It receives the exception and its return value is used as the ID instead:

```java
// Returns the fallback ID instead of throwing
String fallbackId = "instance-" + UUID.randomUUID();

InstanceService withFallback = InstanceService
    .builder(
        BeanstalkInstanceService.builder().build()
    )
    .fallback(e -> {
        log.warn("Could not determine instance ID", e);
        return fallbackId;
    })
    .build();
```

> [!TIP]
> Create the fallback ID once (as above) if it should stay stable for the lifetime of the application.

## InstanceService in Spring Configuration

* On `prod` and `stage` the instance ID is determined by AWS.
* On `dev` and `test` a mock instance ID is used, e.g. for local development, tests and CI pipelines.

The example uses `FargateInstanceService`. The setup is the same for Elastic Beanstalk: replace `FargateInstanceService` with `BeanstalkInstanceService`.

```java
import io.github.alaugks.aws.app.instance.id.InstanceService;
import io.github.alaugks.aws.app.instance.id.service.FargateInstanceService;
import io.github.alaugks.aws.app.instance.id.service.MockInstanceService;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
public class AwsInstanceConfig {

    private static final Logger log = LoggerFactory.getLogger(AwsInstanceConfig.class);

    @Bean
    @Profile({"prod", "stage"})
    public InstanceService awsInstanceService() {
        String fallbackId = "instance-" + UUID.randomUUID();

        return InstanceService
            .builder(
                FargateInstanceService.builder().build()
            )
            .onInstanceId(
                id -> log.info("InstanceId: {}", id)
            )
            .fallback(e -> {
                log.warn("Could not determine instance ID", e);
                return fallbackId;
            })
            .build();
    }

    @Bean
    @Profile({"dev", "test"})
    public InstanceService awsMockInstanceService() {
        return InstanceService
            .builder(
                MockInstanceService.builder("mock-" + UUID.randomUUID()).build()
            )
            .onInstanceId(
                id -> log.info("InstanceId: {}", id)
            )
            .build();
    }
}
```

## Related Articles

- [Run Spring Scheduler Tasks Only Once Across Multiple Instances With ShedLock](https://alaugks.dev/article/run-spring-scheduler-tasks-only-once-across-multiple-instances-with-shedlock.html)

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
