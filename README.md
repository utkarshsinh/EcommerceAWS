# EcommerceAWS

This Java 17 project uses AWS CDK v2 to define infrastructure for a products
service on Amazon ECS Fargate. Two internal load balancers send traffic to
the same service on port 8080.

```mermaid
flowchart LR
    Link["API Gateway VPC Link"] --> NLB["Internal NLB"]
    NLB -->|TCP 8080| ECS["ProductsService · 2 Fargate tasks"]
    ALB["Internal ALB"] -->|HTTP 8080| ECS
    ECR["ECR · productsservice:1.0.0"] -. image .-> ECS
    ECS -. logs .-> Logs["CloudWatch Logs"]
```

The VPC Link targets the Network Load Balancer. The project defines no
API Gateway routes. The service expects the `productsservice:1.0.0` image
in ECR. Building and publishing that image is a separate step.

## Check the templates locally

Use JDK 17, Maven 3.9 and Node.js 24. The Java CDK library uses Node.js
through jsii. Run this command from the repository root. Maven downloads
dependencies on the first run.

```sh
mvn test
```

The [JUnit suite](src/test/java/com/myorg/ECommerceEcsCdkTest.java) builds
the five stacks without selecting an AWS account. It checks both internal
listeners, the HTTP health check, the container port and the two target
group attachments. It needs no AWS credentials, CDK CLI or running service.

A successful run produces this summary and writes the CloudFormation
templates under `target/cdk-test/`.

```text
Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Open `Nlb.template.json` to inspect the listeners and target groups. In
`ProductsService.template.json`, look for the two entries under the ECS
service's `LoadBalancers` property. Both point to container port 8080.

If jsii rejects the package cache directory in a shared environment, set
`JSII_RUNTIME_PACKAGE_CACHE=disabled` for the test command.

## Where to look

| Stack | What it defines |
| --- | --- |
| [Vpc](src/main/java/com/myorg/VpcStack.java) | A VPC spanning up to two Availability Zones. |
| [Ecr](src/main/java/com/myorg/EcrStack.java) | The `productsservice` image repository with immutable tags. |
| [Cluster](src/main/java/com/myorg/ClusterStack.java) | The `Ecommerce` ECS cluster with Container Insights. |
| [Nlb](src/main/java/com/myorg/NlbStack.java) | Both internal load balancers and the VPC Link to the Network Load Balancer. |
| [ProductsService](src/main/java/com/myorg/ProductsServiceStack.java) | Two Fargate tasks, each with 512 CPU units and 1024 MiB of memory. Configures both listeners and the HTTP health check at `/actuator/health`. |

## Before using an AWS account

The [application entry point](src/main/java/com/myorg/ECommerceEcsCdkApp.java)
specifies an account and region. Review those values and the cached CDK context
before using the CLI. Deployed resources can incur AWS charges. Removing
the ECR stack can delete its images, and the service log group also uses a
destroy policy.
