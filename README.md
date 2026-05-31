# floci-quarkus-demo

A tiny Quarkus orders service that uses [Floci](https://floci.io/) as its local AWS.
It is the companion project for the article
[*"Floci: a Free, Drop-in LocalStack Alternative Built on Quarkus"*](https://blog.omatheusmesmo.dev/en/posts/floci-localstack-alternative/).

The app exposes a REST endpoint that stores an order in **DynamoDB** and writes a
receipt to **S3**. There is no AWS account and no `endpoint-override` anywhere: in
dev and test mode, Quarkus Dev Services start a Floci container automatically and
wire the AWS SDK clients to it.

## What it demonstrates

- A Quarkus app using the `quarkus-amazon-s3` and `quarkus-amazon-dynamodb` extensions.
- **Dev Services with the Floci provider**: one property gives you a real local AWS in
  dev and test, with nothing to start by hand.
- **Init scripts** (LocalStack-style) seeding the stack on startup.
- **Integration tests** that run against the auto-provisioned Floci with zero manual setup.

## How it uses Floci

The whole AWS wiring lives in `src/main/resources/application.properties`:

```properties
quarkus.aws.devservices.provider=floci
quarkus.aws.devservices.floci.image-name=floci/floci:latest-compat
quarkus.aws.devservices.floci.init-scripts-folder=src/main/resources/floci-init
quarkus.aws.devservices.floci.init-completion-msg=floci-init-complete
```

- `provider=floci` tells the `quarkus-amazon-services` Dev Services to start a Floci
  container (instead of the default LocalStack) and point the S3 and DynamoDB clients
  at it. This requires `quarkus-amazon-services` >= 3.18.0; the Quarkus 3.36 platform
  bundles 3.19.0, so it works out of the box.
- `image-name=floci/floci:latest-compat` uses the compat image, which ships the AWS
  CLI, `awslocal`, and boto3 so init scripts can call them.
- `init-scripts-folder` is mounted at `/etc/floci/init/start.d` and runs after the
  HTTP server is up. See `src/main/resources/floci-init/01-init.sh`, which creates an
  `init-bucket` to prove seeding works.
- `init-completion-msg` makes Floci wait for the script's marker line before reporting
  ready, so provisioning never races the first call.

The app itself provisions the resources it needs (the `orders` table and the
`order-receipts` bucket) in `Bootstrap.java` on startup. `quarkus.s3.path-style-access=true`
and the `url` sync client are required for the AWS SDK to talk to a local endpoint.

## Requirements

- Java 25
- Maven 3.9+
- Docker (Dev Services start the Floci container through Testcontainers)
- The Quarkus CLI is optional but handy

Tested on: Java 25 (OpenJDK 25.0.2), Maven 3.9.14, Quarkus 3.36.0
(quarkus-amazon-services 3.19.0), Testcontainers 2.0.5, Docker 29.4.1, Floci 1.5.20.

## Run it (dev mode)

```bash
quarkus dev
# or: mvn quarkus:dev
```

Quarkus starts Floci automatically. Watch for this line:

```text
Dev Services (amazon-floci) for Amazon Services started for services: dynamodb, s3.
```

Then hit the endpoints:

```bash
curl -X POST http://localhost:8080/orders \
  -H 'Content-Type: application/json' \
  -d '{"id":"order-99","customer":"matheus","total":250.0}'
# {"id":"order-99","customer":"matheus","total":250.0}  (HTTP 201)

curl http://localhost:8080/orders/order-99
# {"id":"order-99","customer":"matheus","total":250.0}  (HTTP 200)

curl http://localhost:8080/orders/does-not-exist
# (HTTP 404)
```

## Test it

```bash
mvn test
```

No setup needed. Quarkus starts one Floci container for the test run:

- `OrderResourceTest` drives POST and GET against the auto-provisioned Floci.
- `DevServicesInitScriptsTest` asserts the `init-bucket` created by the init script exists.

```text
Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

## Project layout

```
src/main/java/dev/omatheusmesmo/
  Order.java             # record (DTO)
  OrderService.java      # writes to DynamoDB + S3, reads from DynamoDB
  OrderResource.java     # REST: POST /orders, GET /orders/{id}
  Bootstrap.java         # creates the table and bucket on startup
src/main/resources/
  application.properties # the Floci Dev Services config
  floci-init/01-init.sh  # LocalStack-style init script (creates init-bucket)
src/test/java/dev/omatheusmesmo/
  OrderResourceTest.java          # POST/GET against Dev Services Floci
  DevServicesInitScriptsTest.java # verifies the init script ran
```

## Notes and gotchas

- **Do not** keep `provider=localstack` and only swap `localstack.image-name` to a Floci
  image. The LocalStack Dev Service runs through Testcontainers' `LocalStackContainer`,
  which overrides the image entrypoint with a LocalStack-specific bootstrap; Floci then
  exits immediately ("Wait strategy failed. Container exited with code 0"). Use
  `provider=floci` instead.
- Pick **one** integration approach per module. If you also add the `testcontainers-floci`
  module to drive a `FlociContainer` yourself, you end up with two Floci instances and the
  app may bind to the wrong one. Use Dev Services *or* the Testcontainers module, not both.
- For init scripts that call `aws`/`awslocal`/boto3, you must use the `latest-compat`
  image; the plain `latest` image ships none of them.

## Packaging

```bash
mvn package
java -jar target/quarkus-app/quarkus-run.jar
```

Note that Dev Services only run in dev and test. A packaged app pointed at a real (or
externally running) Floci needs explicit `quarkus.s3.endpoint-override` /
`quarkus.dynamodb.endpoint-override` configuration, as described in the article.
