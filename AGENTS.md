# AGENTS.md

Guidance for coding agents working on this repository. To *use* the library in a consuming service, read
[README.md](README.md) and [docs/](docs/) instead.

jEAP Reaction Observer records how a service reacts to its triggers. A trigger is a consumed message, or with
reaction model version 2 an incoming HTTP request. The reaction is the events, commands and (version 2) outgoing
HTTP requests the service produces in response. The library reports the reactions to the jEAP Reaction Observer
Service, as Kafka events or by HTTP ([docs/reporting-transport.md](docs/reporting-transport.md)).
[docs/how-it-works.md](docs/how-it-works.md) explains the recording flow, the reidentification and the limits.

## Purpose: business flows, not monitoring

Keep this in mind when changing or reviewing the code. The reactions feed the system behavior documentation, so
they must show what a service does in normal operation:

- An execution with a failed HTTP call is deliberately not reported. A reaction caused by a temporary failure
  would document a flow that does not exist.
- What happens inside an HTTP client before it returns, such as a retry by an interceptor, is deliberately not
  observed. Only the outcome the client returns counts. Missing a recovered failure is intended, not a defect
  ([docs/http-requests.md](docs/http-requests.md)).
- An incoming HTTP request counts as a reaction by a fixed rule on the response status
  ([docs/http-triggers.md](docs/http-triggers.md)). The rule is deliberately not configurable, so that services
  on the same reaction model version observe the same.

## Build and test

```bash
./mvnw verify    # full build with all tests; Kafka is embedded, no Docker needed
```

Kafka integration tests extend `ReactionKafkaTestBase` (module `jeap-reaction-observer-test`), which builds on
jEAP Messaging's `KafkaIntegrationTestBase`.

## Module boundaries

- Dependency direction: `core` ← `configuration` ← `core-autoconfigure` / `messaging` / `events` / `http` /
  `http-reporter` ← `starter`.
- `core-autoconfigure`, `http` and `http-reporter`, and with them `configuration`, must not depend on jEAP
  Messaging, Kafka or Avro. A Maven Enforcer rule in each of the three checks it. A service without jEAP Messaging
  runs the core, the HTTP observation and the reporter of the transport `http`.
- The starter is the one artifact of every service, with or without jEAP Messaging:
  - `events` and `messaging` declare `jeap-messaging-infrastructure-kafka` optional. Their auto-configurations are
    guarded with `@ConditionalOnClass(name = ...)` and name classes of jEAP Messaging only as text (`beforeName`),
    so that nothing of it is loaded without it.
  - An Enforcer rule in the starter bans jEAP Messaging, Kafka, Avro, the schema registries and Spring Security
    from its compile and runtime dependencies. The module `starter-without-messaging-it` starts a service with the
    starter and without them.
  - The OAuth2 client dependencies are optional in `http-reporter` for the same reason. A service reporting by
    Kafka gets no Spring Security; a service reporting by HTTP brings its own OAuth2 client starter, which is
    checked at startup.
- `header-starter` must not depend on the other modules, jEAP Messaging, Kafka or Avro (Enforcer rule in its pom).
  It is meant to be added to every jEAP service.
- `http` names a trigger with the `OperationNameResolver` of `header-starter`, so that the trigger and the
  response header never differ. Do not build operation names anywhere else.

## Rules for the code

- **Best-effort.** Recording must never affect business logic. Exceptions in `ReactionObserverService` are caught
  and logged, never propagated. HTTP requests, responses and exceptions pass through unchanged.
- **Never on the observing thread.** `ReactionObserverService` notifies the `ReactionIdentifiedListener` (an
  internal interface between the modules, not an extension point) on a thread of its own, so a slow Kafka broker
  does not delay the observed code. A reaction is marked as identified before the notification and unmarked when
  it fails, so it is identified again next time. Unit tests that expect the notification right away pass
  `Runnable::run`.
- **Identification period.** The marks belong to an `IdentificationPeriod`, replaced when a reaction is observed
  after the period is over, not by a scheduler. Identifying and counting an execution use the same period. A
  report unmarks its reaction only in the period it was marked in. The identification start of the period ends
  the idempotence id of the `ReactionIdentifiedEvent`.
- **One reporter per instance.** The core hands identifications and closed intervals over to one
  `ReactionReporter` (internal, not an extension point), the reporter of the transport the instance reports by.
  - A reporter's auto-configuration carries `@ConditionalOnReportingTransport`.
  - The core (`ReactionObserverAutoConfiguration`) fails the start for a chosen transport without a reporter. It
    runs without one (`ReactionReporter.NONE`) only if the transport followed the service to `http` and
    `http-reporter` is not on the classpath.
  - `ReactionReportingScheduler` closes the intervals for every transport.
  - Transport-neutral code goes into `core` or `core-autoconfigure`, never into `events` or `http-reporter`.
- **The reporter of the transport `http`** (`HttpReactionReporter`) is a state machine on a single thread of its
  own (`ReporterExecutor`). Clock, executor and randomness are injected, so that its tests are deterministic
  (`ManualExecutor`).
  - It creates the reports of an interval once and sends them unchanged, with the same report id, on every
    repetition.
  - Which responses count as success or are repeated, the `Retry-After` handling and the shutdown are in
    [docs/http-reporting.md](docs/http-reporting.md). Keep them in step with the ingestion API of the Reaction
    Observer Service.
  - Its requests go through a JDK `HttpClient` and its token requests through a `RestClient` of its own, never
    through a builder of Spring Boot: the observation of outgoing requests must not see them.
  - Its settings are checked at startup (`HttpReportingSettings`), including everything the Reaction Observer
    Service checks in the envelope of a report.
- **Bounded by design.** Distinct reactions, counts, actions per trigger, HTTP targets and operation names all
  have limits, to cap memory use (values in [docs/how-it-works.md](docs/how-it-works.md) and
  [docs/configuration.md](docs/configuration.md)). Anything that comes from another service and becomes part of
  an action name needs such a limit.
- **The observer's own events** (`ReactionIdentifiedEvent`, `ReactionsObservedEvent`) and
  `MessageProcessingFailedEvent` are filtered out, so they are not observed as reactions.
- **Reaction ids.** The names of coarse actions and the id encoding of HTTP requests are part of the reaction ids.
  Changing them is a migration for the Reaction Observer Service.

## Configuration

- The settings of the library as a whole live in the module `configuration`.
- `jeap.reaction.observer.enabled`: every auto-configuration carries `@ConditionalOnReactionObserverEnabled`
  (any value but `true` switches the observer off). Do not read the switch anywhere else, neither with a
  `@ConditionalOnProperty` of its own nor from the `Environment`. The one exception is
  `UnobservedRestClientBuilderAutoConfiguration`: a service that uses its factory has to start with every
  configuration of the observer, so it depends neither on the switch nor on the reaction model.
- `jeap.reaction.observer.model-version` is the single source of the reaction model:
  - Read it only with `ReactionObserverProperties.of(environment).reactionModel()`, also in conditions, where no
    bean exists yet. `ReactionObserverProperties` is not a bean.
  - Do not bind the property to the `ReactionModel` enum. Spring converts a number to an enum by the position of
    the constant, so `1` would become `V2`.
  - Do not pass the model around as a bean. An application could replace it, and the reported version and the
    observation would disagree.
  - The default is the initial value of the field in `ReactionObserverProperties`, a literal, so that it shows in
    the configuration metadata.
  - With the default version, the library must behave toward the Reaction Observer Service as before.
- `jeap.reaction.observer.reporting.transport` (`kafka` or `http`) is read the same way, with
  `ReactionObserverProperties.of(environment).reportingTransport(classLoader)`, as text and not bound to the enum.
  Not set, it follows the service: `kafka` if jEAP Messaging (its `KafkaConfiguration`) is on the classpath, else
  `http`.
- `jeap.reaction.observer.events.observed-event-rate-seconds` sets the interval for every transport, despite its
  name. It is a setting of `ReactionObserverProperties`.

## Documentation

When public behavior changes, update the matching page under [docs/](docs/) (one topic per file) and the
documentation index in the README.
