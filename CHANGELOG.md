# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/), and this project adheres
to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [12.2.0] - 2026-12-22

### Changed
- Update parent from 15.4.1 to 15.5.0
- update jeap-spring-boot-starters from 25.52.0 to 25.53.1
- No changes. Republished to fix a missing artifact in the previous release.
- Clearer failure of the start when the URL or the client registration of the transport http is missing: it names why
  the transport is http, both settings, and `jeap.reaction.observer.enabled=false` for tests and local runs.
- update jeap-messaging from 19.57.0 to 19.58.0
- update jeap-spring-boot-roles-anywhere-starter from 3.88.0 to 3.89.0
- update jeap-crypto from 11.52.0 to 11.53.1

## [12.1.0] - 2026-12-21

### Changed
- Update parent from 15.3.0 to 15.4.1
- update jeap-spring-boot-starters from 25.51.0 to 25.52.0
- update jeap-messaging from 19.56.0 to 19.57.0
- update jeap-spring-boot-roles-anywhere-starter from 3.87.0 to 3.88.0
- update jeap-crypto from 11.51.0 to 11.52.0
- update jeap-spring-boot-vault-starter from 25.51.0 to 25.52.0

## [12.0.0] - 2026-12-21
### Added
- Property `jeap.reaction.observer.reporting.transport` (`kafka` or `http`) chooses the way an instance reports its
  reactions. Not set, it follows the service: `kafka` with jEAP Messaging, else `http`.
- Module `jeap-reaction-observer-core-autoconfigure`: the Spring configuration of the core, without jEAP Messaging,
  Kafka or Avro. The starter brings it.
- Transport `http`: module `jeap-reaction-observer-http-reporter`, part of the starter, sends the reactions as
  reaction reports to the ingestion API of the Reaction Observer Service (version 15.0.0 or later), authenticated by
  OAuth2 client credentials of a client registration the service brings (e.g. with
  `jeap-spring-boot-security-client-starter`), configured with `jeap.reaction.observer.reporting.http.*`. Missing settings fail the
  start. An interval larger than `jeap.reaction.observer.reporting.http.max-body-size` is sent as several reports.
  Metrics `jeap.reaction.observer.reports` and `jeap.reaction.observer.reports.discarded`.

### Changed
- Internal refactoring without change of behaviour: the core hands identifications and counts over to a reporter of
  the transport; the Kafka event publication is the reporter of the transport `kafka`. Events, reaction ids and the
  reaction model version are unchanged.
- `ReactionsObservedEventScheduler` is replaced by `ReactionReportingScheduler` in the core.
- The starter can be used by every service, also one without jEAP Messaging: it no longer brings jEAP Messaging,
  Kafka, Avro or a schema registry, and activates only what fits the service. The observation of messages and the
  transport `kafka` are active with jEAP Messaging, which services that use it bring themselves; without it the
  starter reports by `http`. Services that got jEAP Messaging only through the starter have to declare a dependency
  on jEAP Messaging (`jeap-messaging-infrastructure-kafka`) themselves to keep reporting by `kafka`.

### Fixed
- Keep Kafka count events distinct when the clock moves back.

## [11.59.0] - 2026-12-19

### Changed
- Update parent from 15.2.0 to 15.3.0
- update jeap-spring-boot-starters from 25.50.0 to 25.51.0
- update jeap-messaging from 19.55.1 to 19.56.0
- update jeap-spring-boot-roles-anywhere-starter from 3.86.0 to 3.87.0
- update jeap-crypto from 11.50.0 to 11.51.0
- update jeap-spring-boot-vault-starter from 25.50.0 to 25.51.0

## [11.58.1] - 2026-12-18
### Changed
- update jeap-messaging from 19.55.0 to 19.55.1
- Fixed flaky encryption integration tests in `jeap-messaging-confluent-schema-registry`: poll until records arrive instead of a single short poll

## [11.58.0] - 2026-12-18

### Changed
- Update parent from 15.1.1 to 15.2.0
- update jeap-spring-boot-starters from 25.49.0 to 25.50.0
- update jeap-messaging from 19.54.0 to 19.55.0
- update jeap-spring-boot-roles-anywhere-starter from 3.85.0 to 3.86.0
- update jeap-crypto from 11.49.0 to 11.50.0
- update jeap-spring-boot-vault-starter from 25.49.0 to 25.50.0

## [11.57.0] - 2026-12-17
### Changed
- update jeap-messaging from 19.53.0 to 19.54.0
- update jeap-crypto from 11.48.0 to 11.49.0
- Improved the validation of Vault key references: the secret engine path and the key name may contain letters, digits, `_`, `-` and `.`, with path segments separated by a single `/`. The path and the key name are each limited to 512 characters. Other secret engine paths and key names are no longer supported, neither in the configuration nor when decrypting existing data.
- Vault key references are now validated when they are created, e.g. from the configuration at application startup.
- Key references and key provider ids that are not valid are no longer included in exception messages.

## [11.56.0] - 2026-12-16

### Changed
- Update parent from 15.1.0 to 15.1.1
- update jeap-spring-boot-starters from 25.48.0 to 25.49.0
- update jeap-messaging from 19.52.0 to 19.53.0
- update jeap-spring-boot-roles-anywhere-starter from 3.84.0 to 3.85.0
- update jeap-crypto from 11.47.0 to 11.48.0
- update jeap-spring-boot-vault-starter from 25.48.0 to 25.49.0

## [11.55.0] - 2026-12-16
### Changed
- update jeap-messaging from 19.51.0 to 19.52.0
- The Glue serializer fails with an explanatory `IllegalStateException` instead of a `NullPointerException` if a value of
  an encrypted message type is serialized without record headers.
- Documented the rotation of the publisher certificate and that encryption requires record headers.

## [11.54.0] - 2026-12-15

### Changed
- Update parent from 15.0.0 to 15.1.0
- update jeap-spring-boot-starters from 25.47.1 to 25.48.0
- update jeap-messaging from 19.50.1 to 19.51.0
- update jeap-spring-boot-roles-anywhere-starter from 3.83.0 to 3.84.0
- update jeap-crypto from 11.46.1 to 11.47.0
- update jeap-spring-boot-vault-starter from 25.47.1 to 25.48.0

## [11.53.1] - 2026-12-15
### Changed
- update jeap-spring-boot-starters from 25.47.0 to 25.47.1
- security-starter: read the client id of access tokens from the claims `client_id`, `azp` and `clientId` (in this order) instead of from `clientId` only. `JeapAuthenticationToken.getClientId()` and the log messages about tokens without an audience now also provide the client id for user tokens issued by Keycloak.
- security-starter: the log message about a token with a non-matching audience now identifies the token (issuer, subject, client id, context, audience).
- update jeap-messaging from 19.50.0 to 19.50.1
- update jeap-crypto from 11.46.0 to 11.46.1
- update jeap-spring-boot-vault-starter from 25.47.0 to 25.47.1

## [11.53.0] - 2026-12-12

### Changed
- Update parent from 14.1.0 to 15.0.0
- update jeap-spring-boot-starters from 25.46.0 to 25.47.0
- update jeap-messaging from 19.49.0 to 19.50.0
- update jeap-crypto from 11.45.0 to 11.46.0
- update jeap-spring-boot-vault-starter from 25.46.0 to 25.47.0
- update jeap-spring-boot-roles-anywhere-starter from 3.82.0 to 3.83.0

## [11.52.0] - 2026-12-11
### Changed
- update jeap-spring-boot-starters from 25.45.0 to 25.46.0
- security-starter: suppress Bearer authentication error descriptions by default (`suppress-error-description: false` opts out); retain suppressed diagnostics at DEBUG when INFO failure logging is disabled (ALVA-486).
- update jeap-messaging from 19.48.0 to 19.49.0
- update jeap-crypto from 11.44.0 to 11.45.0
- update jeap-spring-boot-vault-starter from 25.45.0 to 25.46.0

## [11.51.0] - 2026-12-11

### Changed
- Update parent from 14.0.0 to 14.1.0
- update jeap-spring-boot-starters from 25.44.0 to 25.45.0
- update jeap-messaging from 19.47.0 to 19.48.0
- update jeap-spring-boot-roles-anywhere-starter from 3.81.0 to 3.82.0
- update jeap-crypto from 11.43.0 to 11.44.0
- update jeap-spring-boot-vault-starter from 25.44.0 to 25.45.0

## [11.50.1] - 2026-12-10

### Changed
- Update parent from 13.5.0 to 14.0.0
- update jeap-messaging from 19.46.0 to 19.46.1
- Refactor `CertificateHelperTest` so that the lambdas passed to `assertThrows` contain a single invocation
- update jeap-spring-boot-starters from 25.43.0 to 25.43.2
- postgresql-aws-starter: fix Sonar code smell (empty methods) in the NullParameterRoundtripProbe test helper
- update jeap-messaging from 19.46.1 to 19.46.2
- update jeap-crypto from 11.42.0 to 11.42.1
- update jeap-spring-boot-vault-starter from 25.43.0 to 25.43.1
- postgresql-aws-starter: avoid an additional DB roundtrip per NULL parameter without SQL type (JEAP-7981) by
  setting `spring.jdbc.getParameterType.ignore=true` (Spring does not detect the PostgreSQL driver behind the
  AWS JDBC Wrapper)
- update jeap-spring-boot-vault-starter from 25.43.1 to 25.43.2
- update jeap-spring-boot-starters from 25.43.2 to 25.44.0
- update jeap-messaging from 19.46.2 to 19.47.0
- update jeap-spring-boot-roles-anywhere-starter from 3.80.0 to 3.81.0
- update jeap-crypto from 11.42.1 to 11.43.0
- update jeap-spring-boot-vault-starter from 25.43.2 to 25.44.0

## [11.50.0] - 2026-12-09

### Changed
- Update parent from 13.4.0 to 13.5.0
- update jeap-spring-boot-starters from 25.42.0 to 25.43.0
- update jeap-messaging from 19.45.0 to 19.46.0
- update jeap-spring-boot-roles-anywhere-starter from 3.79.0 to 3.80.0
- update jeap-crypto from 11.41.0 to 11.42.0
- update jeap-spring-boot-vault-starter from 25.42.0 to 25.43.0

## [11.49.0] - 2026-12-09
### Changed
- update jeap-messaging from 19.44.0 to 19.45.0
- Message signing: the certificates of a subscriber certificate chain can now be configured in any order, the chain is
  ordered by issuer/subject relationship before validation
- Message signing: an entry of a subscriber certificate chain can contain several certificates, e.g. a PEM bundle of
  the intermediate and the root certificate

## [11.48.0] - 2026-12-08

### Changed
- Update parent from 13.3.0 to 13.4.0
- update jeap-spring-boot-starters from 25.41.0 to 25.42.0
- update jeap-messaging from 19.43.1 to 19.44.0
- update jeap-crypto from 11.40.0 to 11.41.0
- update jeap-spring-boot-vault-starter from 25.41.0 to 25.42.0
- update jeap-spring-boot-roles-anywhere-starter from 3.78.0 to 3.79.0

## [11.47.1] - 2026-12-07
### Changed
- update jeap-messaging from 19.43.0 to 19.43.1
- jeap-messaging-avro-maven-plugin: when deploying message type artifacts, also treat Nexus rejecting the upload with a
  bare "HTTP Status: 409" as an already deployed artifact instead of failing the build

## [11.47.0] - 2026-12-07

### Changed
- Update parent from 13.2.0 to 13.3.0
- update jeap-spring-boot-starters from 25.40.0 to 25.41.0
- update jeap-messaging from 19.42.0 to 19.43.0
- update jeap-spring-boot-roles-anywhere-starter from 3.77.0 to 3.78.0
- 
- update jeap-crypto from 11.39.0 to 11.40.0
- update jeap-spring-boot-vault-starter from 25.40.0 to 25.41.0

## [11.46.0] - 2026-12-05

### Changed
- Update parent from 13.1.0 to 13.2.0
- update jeap-spring-boot-starters from 25.39.0 to 25.40.0
- update jeap-messaging from 19.41.0 to 19.42.0
- update jeap-spring-boot-roles-anywhere-starter from 3.76.0 to 3.77.0
- update jeap-crypto from 11.38.0 to 11.39.0
- update jeap-spring-boot-vault-starter from 25.39.0 to 25.40.0

## [11.45.0] - 2026-12-04

### Changed
- Update parent from 13.0.0 to 13.1.0
- update jeap-spring-boot-starters from 25.38.0 to 25.39.0
- update jeap-messaging from 19.40.0 to 19.41.0
- update jeap-spring-boot-roles-anywhere-starter from 3.75.0 to 3.76.0
- update jeap-crypto from 11.37.0 to 11.38.0
- update jeap-spring-boot-vault-starter from 25.38.0 to 25.39.0

## [11.44.0] - 2026-12-03

### Changed
- Update parent from 12.0.1 to 13.0.0
- update jeap-spring-boot-starters from 25.37.0 to 25.38.0
- Security starter IT support (`jeap-spring-boot-security-starter-it`): depend on `io.rest-assured:json-path-gpath`
  explicitly, as REST Assured 7 no longer brings a JSON path engine along with `rest-assured`.
- update jeap-messaging from 19.39.0 to 19.40.0
- update jeap-spring-boot-roles-anywhere-starter from 3.74.0 to 3.75.0
- update jeap-crypto from 11.36.0 to 11.37.0
- update jeap-spring-boot-vault-starter from 25.37.0 to 25.38.0
- jeap-messaging-avro-maven-plugin: when deploying message type artifacts, treat Nexus rejecting the upload with a bare
  "HTTP Status: 400" as an already deployed artifact instead of failing the build, so the remaining types still get
  published

## [11.43.0] - 2026-12-02
### Changed
- update jeap-messaging from 19.38.0 to 19.39.0
- The `jeap_messaging_total` metric has a new `encrypted` (`0`/`1`) tag, so it shows per message type whether
  messages are sent and received encrypted
- `KafkaMessagingMetrics.incrementSend` and `incrementConsume` take an additional `encrypted` parameter

## [11.42.0] - 2026-12-01

### Changed
- Update parent from 12.0.0 to 12.0.1
- Publish releases to Maven Central again
- update jeap-spring-boot-starters from 25.35.0 to 25.37.0
- update jeap-messaging from 19.37.0 to 19.38.0
- update jeap-spring-boot-roles-anywhere-starter from 3.73.0 to 3.74.0
- update jeap-crypto from 11.35.0 to 11.36.0
- update jeap-spring-boot-vault-starter from 25.35.0 to 25.37.0

## [11.41.0] - 2026-11-25

### Changed
- Update parent from 11.17.0 to 12.0.0
- Requests with the `QUERY` method, a standard method since Spring Framework 7.1, are named and observed like
  requests with the other standard methods: they get a `JEAP-REACTION-OBSERVATION` header and are observed as
  triggers. Versions 11.39.0 to 11.40.x treat them like requests with another method, see
  [docs/response-header.md](docs/response-header.md#contract)
- update jeap-spring-boot-starters from 25.34.0 to 25.35.0
- Application starter: adapt the reverse proxy defaults to Spring Boot 4.2. The forwarded header strategy now
  defaults to `server.request.header.forwarded.strategy=web-server` (replacing the deprecated
  `server.forward-headers-strategy=NATIVE`), and only if the application sets neither of the two properties itself,
  so an application's own setting of either property is respected (Spring Boot refuses to start if both are set).
  The `server.tomcat.use-relative-redirects=true` default was dropped, as Spring Boot defaults to relative redirects.
- update jeap-messaging from 19.36.0 to 19.37.0
- update jeap-spring-boot-roles-anywhere-starter from 3.72.0 to 3.73.0
- update jeap-crypto from 11.34.0 to 11.35.0
- update jeap-spring-boot-vault-starter from 25.34.0 to 25.35.0

## [11.40.0] - 2026-11-25

### Added
- Reidentification: an instance identifies its reactions again every
  `jeap.reaction.observer.reidentification-period` (24 hours by default, at least 2 seconds and at most
  7 days; the first period of an instance lasts a random 50 to 100 percent of it). An identification that
  never reached the Reaction Observer Service is thereby made up for after one period at the latest, not only
  when the instance restarts.
  Each identification is a message with an idempotence id of its own. Always active, whatever the reaction
  model version, and without a new version of the Reaction Observer Service. See
  [docs/how-it-works.md](docs/how-it-works.md#reidentification)
- Metrics, if the service has a `MeterRegistry`: `jeap_reaction_observer_identified_reactions` (the reactions
  identified in the current period) and `jeap_reaction_observer_dropped_executions_total` (the executions
  the observer dropped, by `reason`). See [docs/how-it-works.md](docs/how-it-works.md#metrics)

### Changed
- Only the executions of identified reactions are counted. An instance that had reached its limit of 4096
  reactions used to count the executions of further reactions without identifying them, and the Reaction
  Observer Service skipped these counts. Such executions are not reported any more and show in the new
  metric instead. The limit holds per identification period, not until the instance restarts, and its warning
  is logged once per period
- A `ReactionsObservedEvent` still reports the counts of at most 4096 distinct reactions. What happens when
  this limit is reached has changed:
  - Before: nothing was counted any more until the next event, not even reactions that already had a count.
  - Now: reactions that already have a count keep being counted. Only the executions of further reactions
    are dropped until the next event, and show in the new metric as `count_limit`.

  Only an instance that observes more than 4096 distinct reactions can reach the limit, see
  [docs/how-it-works.md](docs/how-it-works.md#more-than-4096-distinct-reactions)
- The execution that finds the identification of its reaction rejected at the hand-over for publication
  (queue full, or the service is shutting down) is not counted any more, and shows in the new metric as
  `not_identified`. If another thread observes the same reaction just before the hand-over is rejected, its
  execution has already been counted and stays counted
- `ReactionIdentifiedListener.onReactionIdentified` has a second parameter, the identification start. The
  interface is an internal one between the modules of this library, not an extension point, and is documented
  as such now. An implementation outside of this library has to be adapted
- `jeap.reaction.observer.events.observed-event-rate-seconds` has to be at least 1, a smaller value fails the
  start of the service with a message that names the property. The publication of the counts cannot be
  switched off: the documentation said that a value `<= 0` disables it, but such a service did not start
- The constructor `ReactionObserverService(ReactionIdentifiedListener)` is removed. A service gets its
  `ReactionObserverService` from the starter; code that creates one itself passes the reidentification period,
  a clock and the metrics as well

## [11.39.0] - 2026-11-24

### Added
- Reaction model version 2: the incoming HTTP requests of a servlet web application are observed as triggers,
  named like the operation in the `JEAP-REACTION-OBSERVATION` response header. The messages a service sends and
  the HTTP requests it makes while it handles a request are the actions of that trigger. A request with a status
  below 400 always counts, one with a status of 400 to 499 only if it caused at least one action, one with a
  status of 500 or above or with an exception that leaves Spring MVC never. Requests handled asynchronously are
  not observed as triggers, their actions are reported without a trigger. Like the outgoing requests this needs
  `jeap.reaction.observer.model-version=2`, and a Reaction Observer Service of version 12.26.0 or later. See [docs/http-triggers.md](docs/http-triggers.md)
- A warning at the start of a service whose incoming requests are observed, if the name of the provider
  (`jeap.rest.tracing.application-name`, or else `spring.application.name`) differs from the name of the
  component its reactions are reported for (`jeap.messaging.kafka.service-name`)

### Changed
- Services that already observe by reaction model version 2: upgrade the Reaction Observer Service of the
  platform to version 12.26.0 or later before deploying this version. As of this version, model version 2 also
  observes incoming requests as triggers, and the id of a reaction with such a trigger can be longer than 1024
  characters, which the Reaction Observer Service stores as of version 12.26.0
- No operation name starts or ends with a space any more, in the response header neither: spaces at the start
  and the end of the complete name are dropped, and a provider name (`jeap.rest.tracing.application-name`, or
  else `spring.application.name`) of spaces only counts as not set. A consumer drops these spaces from the name
  it reads from the header, so that consumer and provider identified such an operation differently
- All modules of the Reaction Observer have to be of the same version, to be chosen with the property
  `jeap-reaction-observer.version` of the jEAP parent: a service that observes by reaction model version 2 does
  not start if `jeap-reaction-observer-http` and `jeap-reaction-observer-header-starter`,
  `jeap-reaction-observer-core` or `jeap-reaction-observer-configuration` are of different versions
- The interceptor that sets the response header comes first also among the interceptors a service registers
  with the highest precedence, unless the service orders their `WebMvcConfigurer` with the highest precedence
  as well or the configurer implements `PriorityOrdered`
- An operation whose name a caller does not accept - with a control character, a line or paragraph separator or
  an invisible format character such as a zero-width non-joiner, or with a provider name starting with `//` - is
  not named any more: its responses carry no `JEAP-REACTION-OBSERVATION` header and its requests are not
  observed as triggers. A warning names such an operation once, for at most 20 operations. Callers already
  treated their calls to it like calls answered without the header, so provider and caller identify it alike
- Only requests with a standard method (`GET`, `HEAD`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS`, `TRACE`),
  compared exactly as sent, are named: a request with another method, which a mapping without a method condition
  accepts, gets no `JEAP-REACTION-OBSERVATION` header and is not observed as a trigger. Made-up methods cannot
  make an unbounded number of operations and triggers out of one mapping. This changes the response header of
  every provider, whatever its reaction model version: an extension method such as WebDAV `PROPFIND`, or a
  standard method in another case such as `post` (up to now named as `POST`), was named by older providers and
  is not any more. While provider versions are mixed, a caller observes such a call as a fine action or as a
  call without the header, depending on the provider's version, see
  [docs/response-header.md](docs/response-header.md#contract)
- `jeap-reaction-observer-http` depends on `jeap-reaction-observer-header-starter`, which names the operations.
  A service that uses `jeap-reaction-observer-starter` without the jEAP parent gets the header module with it,
  whatever its reaction model version: it answers requests carrying `JEAP-REACTION-MODEL-VERSION` with the
  `JEAP-REACTION-OBSERVATION` response header, adds `Vary`, and protects the header with a filter. Services with
  the jEAP parent have the header module already. The header can be switched off with
  `jeap.reaction.observer.header.enabled=false`, see [docs/response-header.md](docs/response-header.md)

## [11.38.0] - 2026-11-24

### Changed
- Update parent from 11.16.0 to 11.17.0
- update jeap-spring-boot-starters from 25.33.0 to 25.34.0
- update jeap-messaging from 19.35.0 to 19.36.0
- update jeap-spring-boot-roles-anywhere-starter from 3.71.0 to 3.72.0
- update jeap-crypto from 11.33.0 to 11.34.0
- update jeap-spring-boot-vault-starter from 25.33.0 to 25.34.0

## [11.37.0] - 2026-11-19

### Added
- Reaction model version 2: outgoing HTTP requests of `RestClient`s are observed as actions (new module
  `jeap-reaction-observer-http`, part of the starter), named by the provider's `JEAP-REACTION-OBSERVATION`
  response header or else coarsely by the called target. Opt in with `jeap.reaction.observer.model-version=2`
  once the Reaction Observer Service supports model version 2; the default stays `1`. See
  [docs/http-requests.md](docs/http-requests.md)
- With reaction model version 2 Spring buffers the request bodies of the observed `RestClient`s in memory,
  because the observation adds an interceptor to them. A client that has to stream large request bodies can be
  created without the observation with the new `UnobservedRestClientBuilderFactory`, see
  [Clients without observation](docs/http-requests.md#clients-without-observation)

### Changed
- `ReactionIdentifiedEvent` 2.1.0 and `ReactionsObservedEvent` 1.1.0 report the reaction model version; the
  idempotence id of `ReactionIdentifiedEvent` contains the service instance identifier, the model version and
  the time at which the instance began to report its reactions, so that it identifies one report.
  `ReactionIdentifiedEventBuilder.buildEvent` takes these three values as further parameters
- New module `jeap-reaction-observer-configuration` (part of the starter) with the settings of the library as a
  whole
- The `ReactionIdentifiedEvent` is published in a thread of its own: a slow or unreachable Kafka broker no
  longer delays the observed code, e.g. an outgoing HTTP request outside of a trigger. A failed publication is
  retried the next time the reaction occurs

## [11.36.0] - 2026-11-19

### Changed
- Update parent from 11.15.0 to 11.16.0
- update jeap-messaging from 19.34.0 to 19.35.0
- update jeap-spring-boot-roles-anywhere-starter from 3.70.0 to 3.71.0
- update jeap-crypto from 11.32.0 to 11.33.0
- update jeap-spring-boot-vault-starter from 25.32.0 to 25.33.0

## [11.35.0] - 2026-11-17

### Changed
- Update parent from 11.14.0 to 11.15.0
- update jeap-messaging from 19.33.1 to 19.34.0
- update jeap-spring-boot-roles-anywhere-starter from 3.69.0 to 3.70.0
- update jeap-crypto from 11.31.0 to 11.32.0
- update jeap-spring-boot-vault-starter from 25.31.0 to 25.32.0

## [11.34.1] - 2026-11-16
### Changed
- update jeap-messaging from 19.33.0 to 19.33.1
- How-to guides under `docs/how-tos/` for integrating Kafka into a service, declaring message contracts,
  using the idempotent message handler, configuring error handling, updating the message type registry,
  enabling message signing, switching from Confluent to AWS Glue + MSK IAM authentication, and evolving
  a self-consumed message type

## [11.34.0] - 2026-11-14

### Changed
- Update parent from 11.13.0 to 11.14.0
- update jeap-messaging from 19.32.0 to 19.33.0
- update jeap-spring-boot-roles-anywhere-starter from 3.68.0 to 3.69.0
- update jeap-crypto from 11.30.0 to 11.31.0
- update jeap-spring-boot-vault-starter from 25.30.0 to 25.31.0

## [11.33.0] - 2026-11-10

### Changed
- Update parent from 11.12.0 to 11.13.0
- update jeap-messaging from 19.31.0 to 19.32.0
- update jeap-spring-boot-roles-anywhere-starter from 3.67.0 to 3.68.0
- update jeap-crypto from 11.29.0 to 11.30.0
- update jeap-spring-boot-vault-starter from 25.29.0 to 25.30.0

## [11.32.0] - 2026-11-09

### Changed
- Update parent from 11.11.0 to 11.12.0
- update jeap-messaging from 19.30.0 to 19.31.0
- update jeap-spring-boot-roles-anywhere-starter from 3.66.0 to 3.67.0
- update jeap-crypto from 11.28.0 to 11.29.0
- update jeap-spring-boot-vault-starter from 25.28.0 to 25.29.0

## [11.31.0] - 2026-11-05

### Added
- New standalone `jeap-reaction-observer-header-starter` module setting the `JEAP-REACTION-OBSERVATION`
  response header on requests carrying `JEAP-REACTION-MODEL-VERSION`, see [docs/response-header.md](docs/response-header.md)
  (long operation names are shortened with a SHA-256 suffix)

## [11.30.0] - 2026-11-04
### Changed
- update jeap-messaging from 19.29.0 to 19.30.0
- Message type registry verifier compares existing schema files by the schema they define: comments,
  documentation and formatting may change, schema changes are still rejected
- Unused-import check of the message type registry verifier no longer depends on comments or formatting
- Message type registry verifier reports changed common files and changed message type schemas in one run
- Lexical errors in Avro IDL files (e.g. an unterminated comment or an invalid unicode escape such as a Windows path
  in a comment) are reported as parse errors instead of aborting the build

## [11.29.0] - 2026-11-03

### Changed
- Update parent from 11.10.0 to 11.11.0
- update jeap-messaging from 19.28.0 to 19.29.0
- update jeap-spring-boot-roles-anywhere-starter from 3.65.0 to 3.66.0
- update jeap-crypto from 11.27.0 to 11.28.0
- update jeap-spring-boot-vault-starter from 25.27.0 to 25.28.0

## [11.28.0] - 2026-11-03

### Changed
- Update parent from 11.9.2 to 11.10.0
- update jeap-messaging from 19.27.0 to 19.28.0
- update jeap-spring-boot-roles-anywhere-starter from 3.64.0 to 3.65.0
- update jeap-crypto from 11.26.0 to 11.27.0
- update jeap-spring-boot-vault-starter from 25.26.0 to 25.27.0

## [11.27.0] - 2026-10-31

### Changed
- Update parent from 11.9.1 to 11.9.2
- update jeap-messaging from 19.26.0 to 19.27.0
- update jeap-spring-boot-roles-anywhere-starter from 3.63.0 to 3.64.0
- update jeap-crypto from 11.25.0 to 11.26.0
- update jeap-spring-boot-vault-starter from 25.25.0 to 25.26.0

## [11.26.0] - 2026-10-28

### Changed
- Update parent from 11.9.0 to 11.9.1
- update jeap-messaging from 19.25.0 to 19.26.0
- update jeap-spring-boot-roles-anywhere-starter from 3.62.0 to 3.63.0
- update jeap-crypto from 11.24.0 to 11.25.0
- update jeap-spring-boot-vault-starter from 25.24.0 to 25.25.0

## [11.25.0] - 2026-10-27

### Changed
- Update parent from 11.8.1 to 11.9.0
- update jeap-messaging from 19.24.0 to 19.25.0
- update jeap-spring-boot-roles-anywhere-starter from 3.61.0 to 3.62.0
- update jeap-crypto from 11.23.0 to 11.24.0
- update jeap-spring-boot-vault-starter from 25.23.0 to 25.24.0

## [11.24.0] - 2026-10-27

### Changed
- Update parent from 11.8.0 to 11.8.1
- update jeap-messaging from 19.23.0 to 19.24.0
- update jeap-spring-boot-roles-anywhere-starter from 3.60.0 to 3.61.0
- update jeap-crypto from 11.22.0 to 11.23.0
- update jeap-spring-boot-vault-starter from 25.22.0 to 25.23.0

## [11.23.0] - 2026-10-27
### Changed
- update jeap-messaging from 19.22.0 to 19.23.0
- Classify a database failover with the AWS Advanced JDBC Wrapper (`SQLException` with SQLState `08S02`) as
  `TEMPORARY`, also when it is wrapped, e.g. in a `DataAccessResourceFailureException`.

## [11.22.0] - 2026-10-26

### Changed
- Update parent from 11.7.0 to 11.8.0
- update jeap-messaging from 19.21.0 to 19.22.0
- update jeap-spring-boot-roles-anywhere-starter from 3.59.0 to 3.60.0
- update jeap-crypto from 11.21.0 to 11.22.0
- update jeap-spring-boot-vault-starter from 25.21.0 to 25.22.0

## [11.21.0] - 2026-10-24

### Changed
- Update parent from 11.6.0 to 11.7.0
- update jeap-messaging from 19.20.0 to 19.21.0
- update jeap-crypto from 11.20.0 to 11.21.0
- update jeap-spring-boot-vault-starter from 25.20.0 to 25.21.0
- update jeap-spring-boot-roles-anywhere-starter from 3.58.0 to 3.59.0

## [11.20.0] - 2026-10-20

### Changed
- Update parent from 11.5.0 to 11.6.0
- update jeap-messaging from 19.19.0 to 19.20.0
- update jeap-spring-boot-roles-anywhere-starter from 3.57.0 to 3.58.0
- update jeap-crypto from 11.19.0 to 11.20.0
- update jeap-spring-boot-vault-starter from 25.19.0 to 25.20.0

## [11.19.0] - 2026-10-17

### Changed
- Update parent from 11.4.1 to 11.5.0
- update jeap-messaging from 19.18.0 to 19.19.0
- update jeap-spring-boot-roles-anywhere-starter from 3.56.0 to 3.57.0
- update jeap-crypto from 11.18.0 to 11.19.0
- update jeap-spring-boot-vault-starter from 25.18.0 to 25.19.0

## [11.18.0] - 2026-10-15
### Changed
- update jeap-messaging from 19.17.1 to 19.18.0
- update jeap-crypto from 11.17.0 to 11.18.0
- update jeap-spring-boot-vault-starter from 25.17.0 to 25.18.0
- Add the platform-independent `@RetryOnDatabaseFailover` annotation. Retryable failures remain
  limited to the supported AWS JDBC failover case.
- Deprecate `@RetryOnAwsJdbcFailover` in favor of `@RetryOnDatabaseFailover`; retain it as a
  compatibility alias with the same retry settings.

## [11.17.1] - 2026-10-14
### Changed
- update jeap-messaging from 19.17.0 to 19.17.1
- Consolidate error-handling documentation and configuration, preserve consumer safety guidance, and link service setup to the EHS documentation.

## [11.17.0] - 2026-10-13

### Changed
- Update parent from 11.4.0 to 11.4.1
- update jeap-messaging from 19.16.0 to 19.17.0
- update jeap-spring-boot-roles-anywhere-starter from 3.55.0 to 3.56.0
- update jeap-crypto from 11.16.0 to 11.17.0
- update jeap-spring-boot-vault-starter from 25.16.0 to 25.17.0

## [11.16.0] - 2026-10-10

### Changed
- Update parent from 11.2.0 to 11.4.0
- update jeap-messaging from 19.15.2 to 19.16.0
- update jeap-spring-boot-roles-anywhere-starter from 3.54.0 to 3.55.0
- update jeap-crypto from 11.15.0 to 11.16.0
- update jeap-spring-boot-vault-starter from 25.15.0 to 25.16.0

## [11.15.2] - 2026-10-08
### Changed
- update jeap-messaging from 19.15.1 to 19.15.2
- Removed the duplicated processing round cleanup in the contract annotation processors without changing their behaviour.

## [11.15.1] - 2026-10-08
### Changed
- update jeap-messaging from 19.15.0 to 19.15.1
- Clean up the contract annotation processors and the schema extraction without changing their behaviour: no longer catch `Error`, and reduce the complexity of the schema classfile and source readers.

## [11.15.0] - 2026-10-07
### Changed
- update jeap-messaging from 19.14.0 to 19.15.0
- Generate and upload Avro schemas with message contracts without executing message classes, avoiding registry access in the Message Contract Service. Schema generation and upload can be disabled independently.

## [11.14.0] - 2026-10-05
### Changed
- update jeap-messaging from 19.13.0 to 19.14.0
- Automatically classify known transient framework and jEAP exceptions as `TEMPORARY` for the Error Handling
  Service, with an `ExceptionTemporalityResolver` hook for application-specific classification.

## [11.13.0] - 2026-10-05

### Changed
- Update parent from 11.1.3 to 11.2.0
- update jeap-messaging from 19.12.0 to 19.13.0
- update jeap-spring-boot-roles-anywhere-starter from 3.53.0 to 3.54.0
- update jeap-crypto from 11.14.0 to 11.15.0
- update jeap-spring-boot-vault-starter from 25.14.0 to 25.15.0

## [11.12.0] - 2026-10-01

### Changed
- Update parent from 11.1.2 to 11.1.3
- update jeap-messaging from 19.11.0 to 19.12.0
- update jeap-spring-boot-roles-anywhere-starter from 3.52.0 to 3.53.0
- update jeap-crypto from 11.13.0 to 11.14.0
- update jeap-spring-boot-vault-starter from 25.13.0 to 25.14.0

## [11.11.0] - 2026-10-01

### Changed
- Update parent from 11.1.1 to 11.1.2
- update jeap-messaging from 19.10.0 to 19.11.0
- update jeap-spring-boot-roles-anywhere-starter from 3.51.0 to 3.52.0
- update jeap-crypto from 11.12.0 to 11.13.0
- update jeap-spring-boot-vault-starter from 25.12.0 to 25.13.0

## [11.10.0] - 2026-09-29

### Changed
- Update parent from 11.1.0 to 11.1.1
- update jeap-messaging from 19.9.0 to 19.10.0
- update jeap-spring-boot-roles-anywhere-starter from 3.50.0 to 3.51.0
- update jeap-crypto from 11.11.0 to 11.12.0
- update jeap-spring-boot-vault-starter from 25.11.0 to 25.12.0

## [11.9.0] - 2026-09-26

### Changed
- Update parent from 11.0.0 to 11.1.0
- update jeap-messaging from 19.8.0 to 19.9.0
- update jeap-spring-boot-roles-anywhere-starter from 3.49.0 to 3.50.0
- update jeap-crypto from 11.10.0 to 11.11.0
- update jeap-spring-boot-vault-starter from 25.10.0 to 25.11.0

## [11.8.0] - 2026-09-24
### Changed
- update jeap-messaging from 19.7.0 to 19.8.0
- update jeap-crypto from 11.9.0 to 11.10.0
- update jeap-spring-boot-vault-starter from 25.9.0 to 25.10.0
- Add configurable transaction retries for AWS JDBC Wrapper `FailoverSuccessSQLException` errors with SQL state
  `08S02`. Applications can opt in individual methods with `@RetryOnAwsJdbcFailover` or enable retries globally;
  every retryable top-level invocation gets a new transaction per attempt, existing `REQUIRED` transactions retain
  their atomicity, and unknown transaction outcomes are not retried.
- Retry failover errors only after observed rollback or transaction-begin failure; exclude committed attempts
  and uncertain completion outcomes, preserving checked-exception and `noRollbackFor` semantics.
- Preserve the original database failure when failover retry backoff is interrupted, attaching the interruption
  as a suppressed exception and retaining the thread's interrupt flag.
- Use the transaction context stack instead of a redundant nesting-depth counter.

## [11.7.0] - 2026-09-22

### Changed
- Update parent from 10.0.1 to 11.0.0
- update jeap-messaging from 19.6.0 to 19.7.0
- update jeap-spring-boot-roles-anywhere-starter from 3.48.0 to 3.49.0
- update jeap-crypto from 11.8.0 to 11.9.0
- update jeap-spring-boot-vault-starter from 25.8.0 to 25.9.0

## [11.6.0] - 2026-09-22

### Changed
- Update parent from 9.7.1 to 10.0.1
- update jeap-messaging from 19.5.0 to 19.6.0
- update jeap-spring-boot-roles-anywhere-starter from 3.46.0 to 3.48.0
- update jeap-crypto from 11.6.0 to 11.8.0
- Update parent from 10.0.0 to 10.0.1
- update jeap-spring-boot-vault-starter from 25.7.0 to 25.8.0

## [11.5.0] - 2026-09-17

### Changed
- Update parent from 9.6.2 to 9.7.1
- Update parent from 9.6.2 to 9.7.0
- update jeap-messaging from 19.4.0 to 19.5.0
- update jeap-spring-boot-roles-anywhere-starter from 3.44.0 to 3.46.0
- update jeap-crypto from 11.4.0 to 11.6.0
- Update parent from 9.7.0 to 9.7.1
- update jeap-spring-boot-vault-starter from 25.5.0 to 25.6.0
- Configure the AWS JDBC Wrapper's HikariCP exception override so recoverable failover connections are not evicted.

## [11.4.0] - 2026-09-15

### Changed
- Update parent from 9.6.1 to 9.6.2
- update jeap-messaging from 19.3.0 to 19.4.0
- update jeap-spring-boot-roles-anywhere-starter from 3.43.0 to 3.44.0
- update jeap-crypto from 11.3.0 to 11.4.0
- update jeap-spring-boot-vault-starter from 25.3.0 to 25.4.0

## [11.3.0] - 2026-09-15

### Changed
- Update parent from 9.6.0 to 9.6.1
- update jeap-messaging from 19.2.0 to 19.3.0
- update jeap-spring-boot-roles-anywhere-starter from 3.42.0 to 3.43.0
- update jeap-crypto from 11.2.0 to 11.3.0
- update jeap-spring-boot-vault-starter from 25.2.0 to 25.3.0

## [11.2.0] - 2026-09-12

### Changed
- Update parent from 9.5.0 to 9.6.0
- update jeap-messaging from 19.1.0 to 19.2.0
- update jeap-crypto from 11.1.0 to 11.2.0
- update jeap-spring-boot-vault-starter from 25.1.0 to 25.2.0
- update jeap-spring-boot-roles-anywhere-starter from 3.41.0 to 3.42.0

## [11.1.0] - 2026-09-11

### Changed
- Update parent from 9.4.2 to 9.5.0
- update jeap-messaging from 19.0.0 to 19.1.0
- update jeap-spring-boot-roles-anywhere-starter from 3.40.0 to 3.41.0
- update jeap-crypto from 11.0.0 to 11.1.0
- update jeap-spring-boot-vault-starter from 25.0.0 to 25.1.0

## [11.0.0] - 2026-09-11
### Changed
- update jeap-messaging from 18.14.0 to 19.0.0
- update jeap-crypto from 10.31.0 to 11.0.0
- update jeap-spring-boot-vault-starter from 24.33.0 to 25.0.0
- Default the AWS Advanced JDBC Wrapper dialect to `aurora-pg`, avoiding database-dialect auto-detection for Aurora
  PostgreSQL. Applications using standard RDS PostgreSQL must override
  `jeap.datasource.aws.wrapper.target-data-source-properties.wrapperDialect=rds-pg`.

## [10.31.0] - 2026-09-10

### Changed
- Update parent from 9.4.1 to 9.4.2
- update jeap-messaging from 18.13.0 to 18.14.0
- update jeap-spring-boot-roles-anywhere-starter from 3.39.0 to 3.40.0
- update jeap-crypto from 10.30.0 to 10.31.0
- update jeap-spring-boot-vault-starter from 24.32.0 to 24.33.0

## [10.30.0] - 2026-09-09

### Changed
- Update parent from 9.4.0 to 9.4.1
- update jeap-messaging from 18.12.0 to 18.13.0
- update jeap-spring-boot-roles-anywhere-starter from 3.38.0 to 3.39.0
- update jeap-crypto from 10.29.0 to 10.30.0
- update jeap-spring-boot-vault-starter from 24.31.0 to 24.32.0

## [10.29.0] - 2026-09-09
### Changed
- update jeap-messaging from 18.11.0 to 18.12.0
- update jeap-crypto from 10.28.0 to 10.29.0
- update jeap-spring-boot-vault-starter from 24.30.0 to 24.31.0
- Optional local caching of token introspection responses, configurable per authorization server and independently
  of the introspection mode (`...introspection.cache.enabled`, `.maximum-size`, `.time-to-live`; disabled by default)
  and backed by Caffeine. Whether the introspection responses may be cached is up to the application: only the
  transparent introspection enriching a token is served from the cache, explicit validity checks
  (`JeapJwtIntrospection.isValid`) always query the introspection endpoint and update the cache with the result.
  Cached responses are unmodifiable, never outlive the token or the response's own `exp`, and are keyed by issuer,
  `jti` and a SHA-256 hash of the token value; tokens without `jti` are not cached. Applications can replace the
  default cache by providing a `JeapTokenIntrospectionCacheFactory` bean. Added a new metric for cache lookups:
  `jeap.security.token.introspection.cache.lookups` (tags `issuer`, `result`). For analyzing the caching behavior,
  cache lookups and changes of the cache content are logged on level `trace` of the logger
  `ch.admin.bit.jeap.security.resource.introspection`. Note that Caffeine on the classpath makes Spring Boot's cache
  auto-configuration select Caffeine for applications using `@EnableCaching` without an explicit `spring.cache.type`
  advising otherwise.

## [10.28.0] - 2026-09-09

### Changed
- Update parent from 9.3.0 to 9.4.0
- update jeap-messaging from 18.10.1 to 18.11.0
- update jeap-spring-boot-roles-anywhere-starter from 3.37.0 to 3.38.0
- update jeap-crypto from 10.27.0 to 10.28.0
- update jeap-spring-boot-vault-starter from 24.29.0 to 24.30.0

## [10.27.1] - 2026-09-08
### Changed
- update jeap-messaging from 18.10.0 to 18.10.1
- Exempt the framework-owned `ModulithPublicationProcessingFailedEvent` from producer contract validation.
- Clarify that source microservices still require retry/discard consumer contracts, checked by the enabled starter
  at startup.

## [10.27.0] - 2026-09-05

### Changed
- Update parent from 9.2.2 to 9.3.0
- update jeap-messaging from 18.9.0 to 18.10.0
- update jeap-spring-boot-roles-anywhere-starter from 3.36.0 to 3.37.0
- update jeap-crypto from 10.26.0 to 10.27.0
- update jeap-spring-boot-vault-starter from 24.28.0 to 24.29.0

## [10.26.0] - 2026-09-03
### Changed
- update jeap-messaging from 18.8.0 to 18.9.0
- update jeap-crypto from 10.25.0 to 10.26.0
- update jeap-spring-boot-vault-starter from 24.27.0 to 24.28.0
- Error responses from paths handled by `jeap-spring-boot-web-config-starter` now use
  `Cache-Control: no-store` instead of inheriting long-lived caching based on the request suffix.
  Cacheable responses now also emit standards-compliant HTTP dates in the `Expires` header.
- Resolve the built-in introspection conditions' fallback with `BindResult.orElseGet` instead of `orElse` so that the
  unboxed result is non-null by contract, addressing a SonarQube null-pointer finding. No behavior change.

## [10.25.0] - 2026-09-03

### Changed
- Update parent from 9.2.1 to 9.2.2
- update jeap-messaging from 18.7.0 to 18.8.0
- update jeap-spring-boot-roles-anywhere-starter from 3.35.0 to 3.36.0
- update jeap-crypto from 10.24.0 to 10.25.0
- update jeap-spring-boot-vault-starter from 24.26.0 to 24.27.0

## [10.24.0] - 2026-09-02
### Changed
- update jeap-messaging from 18.6.0 to 18.7.0
- update jeap-crypto from 10.23.0 to 10.24.0
- update jeap-spring-boot-vault-starter from 24.25.0 to 24.26.0
- `jeap.security.oauth2.resourceserver.strict-audience-validation` (`off`/`on`/`warn`, default `off`): with `on`,
  access tokens in the USER and SYS contexts without an `aud` claim are rejected instead of being treated as valid for
  every resource; `warn` keeps accepting them but logs a warning identifying the token as a migration aid. Tokens in the
  B2B context remain unchecked. `on` will become the default in a future release.
- `JwsBuilder.withEmptyAudience()` (security test support): mints a token with an explicitly empty `aud` claim
  (`"aud": []`), which Nimbus' `JWTClaimsSet` cannot express, to test how a resource server treats such tokens.
- Introspection mode `CUSTOM` now actually uses the `JeapJwtIntrospectionCondition` bean provided by the application:
  the built-in condition previously did not back off because it checked a wrong property key. A custom condition bean
  combined with any other introspection mode now fails the application startup with a descriptive error, as such a bean
  would not be used.
- `jeap.security.oauth2.resourceserver.b2b-gateway.jwks-connect-timeout-in-millis` and
  `...b2b-gateway.jwks-read-timeout-in-millis` are now applied when fetching the B2B gateway's JWKS. They were
  accepted but silently ignored, the defaults of 15000 ms being used instead.
- The token introspection client id (`...introspection.client-id`) is now optional: if not configured, the resource id
  (`resource-id`, defaulting to `spring.application.name`) is used, as Keycloak requires the introspection client id to
  be identical to the resource id.

## [10.23.0] - 2026-09-02

### Changed
- Update parent from 9.2.0 to 9.2.1
- update jeap-messaging from 18.5.0 to 18.6.0
- update jeap-spring-boot-roles-anywhere-starter from 3.34.0 to 3.35.0
- update jeap-crypto from 10.22.0 to 10.23.0
- update jeap-spring-boot-vault-starter from 24.24.0 to 24.25.0

## [10.22.0] - 2026-08-29

### Changed
- Update parent from 9.1.0 to 9.2.0
- update jeap-messaging from 18.4.3 to 18.5.0
- update jeap-spring-boot-roles-anywhere-starter from 3.33.1 to 3.34.0
- update jeap-crypto from 10.21.2 to 10.22.0
- update jeap-spring-boot-vault-starter from 24.23.1 to 24.24.0

## [10.21.3] - 2026-08-28
### Changed
- update jeap-messaging from 18.4.2 to 18.4.3
- update jeap-crypto from 10.21.1 to 10.21.2
- Exclude both AWS SDK Apache HTTP clients when using the URL connection client.

## [10.21.2] - 2026-08-28
### Changed
- update jeap-messaging from 18.4.1 to 18.4.2
- update jeap-crypto from 10.21.0 to 10.21.1
- update jeap-spring-boot-vault-starter from 24.23.0 to 24.23.1
- Exclude both AWS SDK Apache HTTP clients when using the URL connection client.

## [10.21.1] - 2026-08-28
### Changed
- update jeap-messaging from 18.4.0 to 18.4.1
- update jeap-crypto from 10.21.0 to 10.21.1
- update jeap-spring-boot-vault-starter from 24.23.0 to 24.23.1
- Exclude both AWS SDK Apache HTTP clients when using the URL connection client.

## [10.21.0] - 2026-08-27

### Changed
- Update parent from 9.0.3 to 9.1.0
- update jeap-messaging from 18.3.0 to 18.4.0
- update jeap-spring-boot-roles-anywhere-starter from 3.32.0 to 3.33.0
- update jeap-crypto from 10.20.0 to 10.21.0
- update jeap-spring-boot-vault-starter from 24.22.0 to 24.23.0

## [10.20.0] - 2026-08-27

### Changed
- Update parent from 9.0.1 to 9.0.3
- update jeap-messaging from 18.2.2 to 18.3.0
- update jeap-spring-boot-roles-anywhere-starter from 3.30.1 to 3.32.0
- update jeap-crypto from 10.19.2 to 10.20.0
- update jeap-spring-boot-vault-starter from 24.20.1 to 24.22.0
- Update parent from 9.0.2 to 9.0.3

## [10.19.1] - 2026-08-27
### Changed
- update jeap-messaging from 18.2.1 to 18.2.2
- update jeap-spring-boot-roles-anywhere-starter from 3.30.0 to 3.30.1

## [10.19.0] - 2026-08-26
### Changed
- update jeap-messaging from 18.1.0 to 18.2.0
- Migrate jEAP-owned JSON databinding to Jackson 3 and remove the unused AWS SDK v1 Glue dependency.
- update jeap-messaging from 18.2.0 to 18.2.1
- update jeap-crypto from 10.19.0 to 10.19.2
- Exclude the AWS SDK Apache 5 HTTP client when using the URL connection client.

## [10.18.0] - 2026-08-22

### Changed
- Update parent from 9.0.0 to 9.0.1
- update jeap-messaging from 18.0.0 to 18.1.0
- update jeap-spring-boot-roles-anywhere-starter from 3.29.0 to 3.30.0
- update jeap-crypto from 10.18.0 to 10.19.0
- update jeap-spring-boot-vault-starter from 24.19.0 to 24.20.0

## [10.17.0] - 2026-08-20

### Changed
- Update parent from 8.13.0 to 9.0.0
- update jeap-messaging from 17.16.0 to 18.0.0
- Update parent from 8.13.0 to 9.0.0, which updates Avro from 1.12.1 to 1.12.2
- Fix failing token introspection when a client id contains colons by URL-encoding the client id and secret before
  using them as basic auth credentials (see RFC 6749).
- Avro 1.12.2 only resolves classes from a schema when they are trusted, so jEAP Messaging installs an Avro
  `ClassSecurityValidator` whitelist. Trusted are the Avro generated types in `ch.admin.bit.jeap` and - as long as
  nothing is configured - in `ch.admin`, the common JDK collection and value types (`UUID`, `java.time`, the legacy
  `java.util.Date` / `java.sql` date types) that a schema can reference via `java-class` / `java-key-class`, and
  whatever `jeap.messaging.avro.trusted-packages` / `jeap.messaging.avro.trusted-classes` name - those regardless of
  whether the class is Avro generated. Being an Avro generated type narrows the built-in packages, it never trusts a
  class on its own. A rejected class is reported with a message naming the two properties, see
  [Avro class whitelist](docs/avro-class-security.md)
- **Tests without a Spring context have to install the avro class whitelist themselves.** A plain unit test that builds,
  serializes or deserializes a generated Avro message now fails with `SecurityException: Forbidden ...` unless it
  installs the whitelist first:
  ```java
  @BeforeAll
  static void installAvroClassWhitelist() {
      AvroClassSecurity.installDefaultIfMissing();
  }
  ```

## [10.16.0] - 2026-08-19

### Changed
- Update parent from 8.12.1 to 8.13.0
- update jeap-messaging from 17.15.0 to 17.16.0
- update jeap-spring-boot-roles-anywhere-starter from 3.27.0 to 3.28.0
- update jeap-crypto from 10.16.0 to 10.17.0
- update jeap-spring-boot-vault-starter from 24.17.0 to 24.18.0

## [10.15.0] - 2026-08-19

### Changed
- Update parent from 8.12.0 to 8.12.1
- update jeap-messaging from 17.14.0 to 17.15.0
- update jeap-spring-boot-roles-anywhere-starter from 3.26.0 to 3.27.0
- update jeap-crypto from 10.15.0 to 10.16.0
- update jeap-spring-boot-vault-starter from 24.16.0 to 24.17.0

## [10.14.0] - 2026-08-18

### Changed
- Update parent from 8.11.0 to 8.12.0
- update jeap-messaging from 17.13.0 to 17.14.0
- update jeap-spring-boot-roles-anywhere-starter from 3.25.0 to 3.26.0
- update jeap-crypto from 10.14.0 to 10.15.0
- update jeap-spring-boot-vault-starter from 24.15.0 to 24.16.0

## [10.13.0] - 2026-08-17

### Changed
- Update parent from 8.10.0 to 8.11.0
- update jeap-messaging from 17.12.0 to 17.13.0
- update jeap-spring-boot-roles-anywhere-starter from 3.24.0 to 3.25.0
- update jeap-crypto from 10.13.0 to 10.14.0
- update jeap-spring-boot-vault-starter from 24.14.0 to 24.15.0

## [10.12.0] - 2026-08-13

### Changed
- Update parent from 8.9.1 to 8.10.0
- update jeap-messaging from 17.11.0 to 17.12.0
- update jeap-spring-boot-roles-anywhere-starter from 3.23.0 to 3.24.0
- update jeap-crypto from 10.12.0 to 10.13.0
- update jeap-spring-boot-vault-starter from 24.12.0 to 24.14.0

## [10.11.0] - 2026-08-12

### Changed
- Update parent from 8.8.0 to 8.9.1
- update jeap-messaging from 17.10.0 to 17.11.0
- update jeap-spring-boot-roles-anywhere-starter from 3.22.0 to 3.23.0
- update jeap-crypto from 10.11.0 to 10.12.0
- update jeap-spring-boot-vault-starter from 24.11.0 to 24.12.0

## [10.10.0] - 2026-08-11

### Changed
- Update parent from 8.7.1 to 8.8.0
- update jeap-messaging from 17.9.0 to 17.10.0
- update jeap-spring-boot-roles-anywhere-starter from 3.21.0 to 3.22.0
- update jeap-crypto from 10.10.0 to 10.11.0
- update jeap-spring-boot-vault-starter from 24.10.0 to 24.11.0

## [10.9.0] - 2026-08-10

### Changed
- Update parent from 8.7.0 to 8.7.1
- update jeap-messaging from 17.8.0 to 17.9.0
- update jeap-spring-boot-roles-anywhere-starter from 3.20.0 to 3.21.0
- update avro-serializer from 8.2.1 to 8.3.1
- update org.eclipse.jgit from 7.6.0.202603022253-r to 7.7.1.202607240634-r
- update jeap-crypto from 10.9.0 to 10.10.0
- update testcontainers-floci from 2.11.0 to 2.13.0
- update jeap-spring-boot-vault-starter from 24.9.0 to 24.10.0
- update aws-advanced-jdbc-wrapper from 4.0.1 to 4.3.0
- update springdoc-openapi from 3.0.3 to 3.1.0

## [10.8.0] - 2026-08-08

### Changed
- Update parent from 8.6.1 to 8.7.0
- update jeap-messaging from 17.7.0 to 17.8.0
- update jeap-spring-boot-roles-anywhere-starter from 3.19.0 to 3.20.0
- update jeap-crypto from 10.8.0 to 10.9.0
- update jeap-spring-boot-vault-starter from 24.8.0 to 24.9.0

## [10.7.0] - 2026-08-04

### Changed
- Update parent from 8.6.0 to 8.6.1
- update jeap-messaging from 17.6.0 to 17.7.0
- update jeap-crypto from 10.7.0 to 10.8.0
- update jeap-spring-boot-vault-starter from 24.7.0 to 24.8.0
- update jeap-spring-boot-roles-anywhere-starter from 3.18.0 to 3.19.0

## [10.6.0] - 2026-08-01

### Changed
- Update parent from 8.5.6 to 8.6.0
- update jeap-messaging from 17.5.0 to 17.6.0
- update jeap-spring-boot-roles-anywhere-starter from 3.17.0 to 3.18.0
- update jeap-crypto from 10.6.1 to 10.7.0
- update jeap-spring-boot-vault-starter from 24.6.1 to 24.7.0

## [10.5.0] - 2026-07-31
### Changed
- update jeap-messaging from 17.4.1 to 17.5.0
- update jeap-spring-boot-roles-anywhere-starter from 3.16.0 to 3.17.0

## [10.4.1] - 2026-07-30
### Changed
- update jeap-messaging from 17.4.0 to 17.4.1
- update jeap-crypto from 10.6.0 to 10.6.1
- update jeap-spring-boot-vault-starter from 24.6.0 to 24.6.1
- `ReadReplicaAwareTransactionManager`: Fixed a race condition in the lazy creation of the transaction counters.
  Transactions started concurrently while the counters were being created could observe a partially initialized
  state and fail with a `NullPointerException`, e.g. when kafka messages are consumed right after startup. Both
  counters are now published together. In addition, a failure to resolve the `MeterRegistry` no longer fails the
  transaction: it is logged once, and the counters are created on a subsequent transaction.

## [10.4.0] - 2026-07-28

### Changed
- Update parent from 8.5.5 to 8.5.6
- update jeap-messaging from 17.3.0 to 17.4.0
- update jeap-crypto from 10.5.0 to 10.6.0
- update jeap-spring-boot-vault-starter from 24.5.0 to 24.6.0
- update jeap-spring-boot-roles-anywhere-starter from 3.15.0 to 3.16.0

## [10.3.0] - 2026-07-28
### Changed
- update jeap-messaging from 17.2.0 to 17.3.0
- update jeap-crypto from 10.4.0 to 10.5.0
- update jeap-spring-boot-vault-starter from 24.4.0 to 24.5.0
- Load the existing monitoring and Actuator defaults early through
  `SpringBootActuatorEndpointActivator`, while retaining lower precedence than application
  configuration. Our working assumption is that loading these defaults later via
  `@PropertySource` allowed Spring Boot 4 to evaluate the Prometheus auto-configuration before the
  endpoint was enabled, so `/actuator/prometheus` was not registered and requests fell through to
  the application's OAuth security chain. The existing `management.endpoint.<id>.enabled`
  properties remain unchanged for backwards compatibility.

## [10.2.0] - 2026-07-25

### Changed
- Update parent from 8.5.4 to 8.5.5
- update jeap-messaging from 17.1.0 to 17.2.0
- update jeap-spring-boot-roles-anywhere-starter from 3.14.0 to 3.15.0
- update jeap-crypto from 10.3.0 to 10.4.0
- update jeap-spring-boot-vault-starter from 24.3.0 to 24.4.0

## [10.1.0] - 2026-07-23

### Changed
- Update parent from 8.5.3 to 8.5.4
- update jeap-messaging from 17.0.0 to 17.1.0
- update jeap-spring-boot-roles-anywhere-starter from 3.13.0 to 3.14.0
- update jeap-crypto from 10.2.0 to 10.3.0
- update jeap-spring-boot-vault-starter from 24.2.0 to 24.3.0

## [10.0.0] - 2026-07-23
### Changed
- update jeap-messaging from 16.3.0 to 17.0.0
- `silentIgnoreWithoutContract` again only suppresses the no-contract log statement: contract enforcement now always
  runs, i.e. messages without a contract are again filtered out on consumption (unless `consumeWithoutContractAllowed`
  is set) and rejected on publication (unless `publishWithoutContractAllowed` is set). The integration test exemption
  from consumer contract checks is now handled by a dedicated internal flag.
- New switch `silentIgnoreWithoutContract` on the `jeap.messaging.contract` metric

## [9.3.0] - 2026-07-23

### Changed
- Update parent from 8.5.2 to 8.5.3
- update jeap-messaging from 16.2.0 to 16.3.0
- update jeap-spring-boot-roles-anywhere-starter from 3.12.0 to 3.13.0
- update jeap-crypto from 10.1.0 to 10.2.0
- update jeap-spring-boot-vault-starter from 24.1.0 to 24.2.0

## [9.2.0] - 2026-07-22

### Changed
- Update parent from 8.5.0 to 8.5.2
- update jeap-messaging from 16.1.0 to 16.2.0
- update jeap-spring-boot-roles-anywhere-starter from 3.11.0 to 3.12.0
- update jeap-crypto from 10.0.0 to 10.1.0
- update jeap-spring-boot-vault-starter from 24.0.0 to 24.1.0

## [9.1.0] - 2026-07-21
### Changed
- update jeap-messaging from 16.0.1 to 16.1.0
- Complete the migration to the standalone WireMock Spring Boot integration.

## [9.0.1] - 2026-07-21
### Changed
- update jeap-messaging from 16.0.0 to 16.0.1
- Remove arbitrary PostgreSQL length limits from the idempotent-processing and test example schema.

## [9.0.0] - 2026-07-17
### Changed
- update jeap-messaging from 15.20.0 to 16.0.0
- update jeap-crypto from 9.16.0 to 10.0.0
- update jeap-spring-boot-vault-starter from 23.15.0 to 24.0.0
- Provide the official WireMock Spring Boot integration without exposing WireMock's Jetty dependencies, replacing direct WireMock standalone dependencies across all modules.

## [8.20.0] - 2026-07-17
### Changed
- update jeap-messaging from 15.19.0 to 15.20.0
- `jeap-messaging-glue-schema-registry`: exclude okio, okio-fakefilesystem, wire-schema and kotlin-scripting-compiler(-impl)-embeddable
  from `schema-registry-serde`. These transitives only serve the serde's protobuf data format support, which is not functional in jEAP
  (wire-runtime already excluded, Avro only). The serde's stale okio 3.4.0 broke okhttp 5.x consumers at runtime, notably the
  OpenTelemetry OTLP trace exporter of the Spring Boot 4 based jeap monitoring starter (`NoSuchMethodError: okio.Okio.socket`).

## [8.19.0] - 2026-07-15

### Changed
- Update parent from 8.4.0 to 8.5.0
- update jeap-messaging from 15.18.0 to 15.19.0
- update jeap-spring-boot-roles-anywhere-starter from 3.10.0 to 3.11.0
- update jeap-crypto from 9.15.0 to 9.16.0
- update jeap-spring-boot-vault-starter from 23.14.0 to 23.15.0

## [8.18.0] - 2026-07-13

### Changed
- Update parent from 8.3.4 to 8.4.0
- update jeap-messaging from 15.17.0 to 15.18.0
- update jeap-spring-boot-roles-anywhere-starter from 3.9.0 to 3.10.0
- update jeap-crypto from 9.14.0 to 9.15.0
- update jeap-spring-boot-vault-starter from 23.13.0 to 23.14.0

## [8.17.0] - 2026-07-09
### Changed
- update jeap-messaging from 15.16.0 to 15.17.0
- update jeap-crypto from 9.13.0 to 9.14.0
- update jeap-spring-boot-vault-starter from 23.12.0 to 23.13.0
- `jeap-spring-boot-security-starter-test`: add named role profiles in `OidcAuthorizationMockServer` via `withRoleProfile(...)`, plus profile switching via `setActiveProfile(...)`.
- `jeap-spring-boot-security-starter-test`: add convenience identity-claim setters in `OidcAuthorizationMockServer` (`withGivenName(...)`, `withFamilyName(...)`, `withName(...)`, `withLocale(...)`) for access token, ID token and userinfo responses.
- `jeap-spring-boot-security-starter-test`: `OidcAuthorizationMockServer.reset()` now restores the default profile and clears runtime OAuth state without rotating the JWKS key.

## [8.16.0] - 2026-07-09
### Changed
- update jeap-messaging from 15.15.0 to 15.16.0
- update jeap-crypto from 9.12.0 to 9.13.0
- update jeap-spring-boot-vault-starter from 23.11.0 to 23.12.0
- Add OIDC Authorization mock server.

## [8.15.0] - 2026-07-09
### Changed
- update jeap-messaging from 15.14.0 to 15.15.0
- update jeap-crypto from 9.11.2 to 9.12.0
- update jeap-spring-boot-vault-starter from 23.10.2 to 23.11.0
- `jeap-spring-boot-swagger`: translate the actuator OpenAPI group's title and description from German to English ("Monitoring Endpunkte" → "Monitoring Endpoints")
- Update documentation 

## [8.14.0] - 2026-07-07
### Changed
- update jeap-messaging from 15.13.2 to 15.14.0
- Idempotent message handler: on PostgreSQL, idempotent processing records are now created with `INSERT ... ON CONFLICT DO NOTHING`,
  so handling the same message concurrently no longer fails the second handler with a duplicate key violation.
  The insert strategy is auto-detected and can be overridden with the new property `jeap.messaging.idempotent-processing.insert-mode`.
- Idempotent message handler: `IdempotentMessageHandlerExecutionSkippedException` now provides `MessageHandlerExceptionInformation`
  with temporality `TEMPORARY` and specific error codes, letting the jEAP error handling service resend skipped messages
  automatically instead of creating a manual task.

## [8.13.2] - 2026-07-06
### Changed
- update jeap-messaging from 15.13.1 to 15.13.2
- update jeap-crypto from 9.11.1 to 9.11.2
- update jeap-spring-boot-vault-starter from 23.10.1 to 23.10.2
- Fix deprecated `@Valid` container annotation on `authServers` in `ResourceServerProperties` (Hibernate Validator warning HV000271)

## [8.13.1] - 2026-07-01
### Changed
- update jeap-messaging from 15.13.0 to 15.13.1
- update jeap-crypto from 9.11.0 to 9.11.1
- update jeap-spring-boot-vault-starter from 23.10.0 to 23.10.1
- Add missing `test` scope to test/mock dependencies (`spring-boot-webmvc-test` in swagger starter, `wiremock-standalone` in security starter)

## [8.13.0] - 2026-06-30

### Changed
- Update parent from 8.3.3 to 8.3.4
- update jeap-messaging from 15.12.1 to 15.13.0
- update jeap-spring-boot-roles-anywhere-starter from 3.8.0 to 3.9.0
- update jeap-crypto from 9.10.0 to 9.11.0
- update jeap-spring-boot-vault-starter from 23.9.0 to 23.10.0

## [8.12.1] - 2026-06-25
### Changed
- update jeap-messaging from 15.12.0 to 15.12.1
- Shorten common lib snapshot versions in the avro maven plugin: the snapshot version is now the timestamp-based version followed by `-SNAPSHOT` (`<timestamp-version>-SNAPSHOT`) instead of embedding the branch name
- Stop generating the additional classifier artifact for common (`*-messaging-common`) types in the avro maven plugin,
  as they only ever exist in a single version and are consumed without a classifier

## [8.12.0] - 2026-06-23

### Changed
- Update parent from 8.3.2 to 8.3.3
- update jeap-messaging from 15.11.0 to 15.12.0
- update jeap-spring-boot-roles-anywhere-starter from 3.7.0 to 3.8.0
- update jeap-crypto from 9.9.0 to 9.10.0
- update jeap-spring-boot-vault-starter from 23.8.0 to 23.9.0

## [8.11.0] - 2026-06-22

### Changed
- Update parent from 8.3.1 to 8.3.2
- update jeap-messaging from 15.10.0 to 15.11.0
- update jeap-spring-boot-roles-anywhere-starter from 3.6.0 to 3.7.0
- update jeap-crypto from 9.8.0 to 9.9.0
- update jeap-spring-boot-vault-starter from 23.7.0 to 23.8.0

## [8.10.0] - 2026-06-18
### Changed
- update jeap-messaging from 15.9.0 to 15.10.0
- refactor the upload artifact in the avro maven plugin to ignore errors if the artifact is already present in the repository

## [8.9.0] - 2026-06-18

### Changed
- Update parent from 8.3.0 to 8.3.1
- update jeap-messaging from 15.8.0 to 15.9.0
- update jeap-spring-boot-roles-anywhere-starter from 3.5.0 to 3.6.0
- update jeap-crypto from 9.7.0 to 9.8.0
- update jeap-spring-boot-vault-starter from 23.6.0 to 23.7.0

## [8.8.0] - 2026-06-17
### Changed
- update jeap-messaging from 15.7.0 to 15.8.0
- update jeap-crypto from 9.6.0 to 9.7.0
- update jeap-spring-boot-vault-starter from 23.5.2 to 23.6.0
- Update parent from 8.2.0 to 8.3.0

## [8.7.0] - 2026-06-17

### Changed
- Update parent from 8.2.0 to 8.3.0
- update jeap-spring-boot-roles-anywhere-starter from 3.4.0 to 3.5.0
- update jeap-crypto from 9.5.0 to 9.6.0
- update jeap-spring-boot-vault-starter from 23.5.0 to 23.5.2
- update jeap-messaging from 15.6.0 to 15.7.0
- Deprecated spring boot starter
- Sonar issues

## [8.6.0] - 2026-06-12

### Changed
- Update parent from 8.1.0 to 8.2.0
- Update logstash to 9.0 (managed from internal parent)
- update jeap-crypto from 9.4.0 to 9.5.0
- Remove logstash version because it is managed by the internal parent now
- update jeap-messaging from 15.5.0 to 15.6.0
- update jeap-spring-boot-roles-anywhere-starter from 3.3.0 to 3.4.0
- update jeap-spring-boot-vault-starter from 23.4.0 to 23.5.0

## [8.5.0] - 2026-06-11
### Changed
  responses (e.g. Spring Boot's welcome page forwarding `/` to `index.html`). ETag content-caching is now disabled
  for FORWARD/INCLUDE dispatches so forwarded responses are served with their full body (without an ETag); regular
  requests keep their ETag unchanged.
- update jeap-messaging from 15.4.0 to 15.5.0
- update jeap-crypto from 9.3.0 to 9.4.0
- update jeap-spring-boot-vault-starter from 23.3.0 to 23.4.0
- `jeap-spring-boot-web-config-starter`: the ShallowEtag filter no longer swallows the body of `forward:`-ed

## [8.4.0] - 2026-06-09
### Changed
- update jeap-messaging from 15.3.0 to 15.4.0
- update jeap-crypto from 9.2.0 to 9.3.0
- update jeap-spring-boot-vault-starter from 23.2.0 to 23.3.0
- Update logstash-logback-encoder from 8.1 to 9.0 (migrates to Jackson 3)
- Update aws-advanced-jdbc-wrapper version to 4.0.1

## [8.3.0] - 2026-06-04

### Changed
- Update parent from 8.0.1 to 8.1.0
- update jeap-spring-boot-roles-anywhere-starter from 3.2.0 to 3.3.0
- update aws-msk-iam-auth from 2.3.5 to 2.3.7
- update avro-serializer from 8.2.0 to 8.2.1
- update jeap-crypto from 9.1.0 to 9.2.0
- update jeap-messaging from 15.2.1 to 15.3.0
- update jeap-spring-boot-vault-starter from 23.1.0 to 23.2.0
- update maven-plugin-testing-harness from 3.5.0 to 3.5.1
- update maven.api from 3.9.14 to 3.9.16

## [8.2.1] - 2026-06-03
### Changed
- update jeap-messaging from 15.2.0 to 15.2.1
- Exclude squareup wire dependency from glue schema registry serde: not used, fixes vulnerability scan (CVE-2026-45799)

## [8.2.0] - 2026-06-01

### Changed
- Update parent from 7.0.0 to 8.0.1
- update jeap-spring-boot-roles-anywhere-starter from 3.1.0 to 3.2.0
- update jeap-crypto from 9.0.0 to 9.1.0
- update jeap-messaging from 15.1.0 to 15.2.0
- update jeap-spring-boot-vault-starter from 23.0.0 to 23.1.0

## [8.1.0] - 2026-05-29
### Changed
- update jeap-messaging from 15.0.0 to 15.1.0
- update jeap-spring-boot-roles-anywhere-starter from 3.0.0 to 3.1.0

## [8.0.0] - 2026-05-27
### Changed
- Official release with spring boot 4

## [6.4.0] - 2026-04-16

### Changed
- Update parent from 6.0.2 to 6.0.3
- update jeap-spring-boot-roles-anywhere-starter from 1.26.0 to 1.27.0
- update jeap-crypto from 7.2.0 to 7.3.0
- update jeap-messaging from 13.3.0 to 13.4.0
- update jeap-spring-boot-vault-starter from 21.2.0 to 21.3.0

## [6.3.0] - 2026-04-13

### Changed
- Update parent from 6.0.0 to 6.0.2
- update jeap-spring-boot-roles-anywhere-starter from 1.24.0 to 1.26.0
- update jeap-crypto from 7.1.0 to 7.2.0
- update jeap-messaging from 13.2.1 to 13.3.0
- update jeap-spring-boot-vault-starter from 21.1.0 to 21.2.0

## [6.2.1] - 2026-04-09
### Changed
- update jeap-messaging from 13.2.0 to 13.2.1
- Signature is not verified if requireSignature is set to false. 

## [6.2.0] - 2026-04-08
### Changed
  retry auth failures instead of stopping, allowing recovery without a restart.
- update jeap-messaging from 13.1.0 to 13.2.0
- Multi-cluster Kafka broker health indicator (`jeapKafka`) exposed via Spring Boot Actuator. 
- Configured `spring.kafka.listener.auth-exception-retry-interval=10s` by default so listener containers

## [6.1.0] - 2026-04-02

### Changed
- Update parent from 5.20.0 to 6.0.0
- update jeap-spring-boot-roles-anywhere-starter from 1.23.0 to 1.24.0
- update jeap-crypto from 7.0.0 to 7.1.0
- update jeap-messaging from 13.0.0 to 13.1.0
- update jeap-spring-boot-vault-starter from 21.0.0 to 21.1.0

## [6.0.0] - 2026-03-31
### Changed
  only (without resource/tenant) now have distinct names to avoid confusion with the role-based overloads:
  | Old method                                  | New method                                              |
  |---------------------------------------------|---------------------------------------------------------|
  | `hasRoleForPartner(operation, partner)`     | `hasOperationForPartner(operation, partner)`            |
  | `hasRoleForAllPartners(operation)`          | `hasOperationForAllPartners(operation)`                 |
  | `getAllRoles(operation)`                    | `getAllRolesForOperation(operation)`                    |
  | `getAllRolesForPartner(operation, partner)` | `getAllRolesForOperationAndPartner(operation, partner)` |
  | `getAllRolesForAllPartners(operation)`      | `getAllRolesForOperationForAllPartners(operation)`      |
  | `getPartnersForRole(operation)`             | `getPartnersForOperation(operation)`                    |
  separator characters (`@`, `%`, `#`, `:`, `!`) are passed as expression parameters instead of decomposed values.
  Access is denied and an error is logged.
- update jeap-messaging from 12.5.0 to 13.0.0
- update jeap-crypto from 6.5.0 to 7.0.0
- update jeap-spring-boot-vault-starter from 20.5.0 to 21.0.0
- **Breaking:** Renamed operation-only methods in `SemanticRoleRepository` for clarity. Methods that query by operation
- Added input validation to `SemanticRoleRepository` that detects misuse where full token role strings containing

## [5.5.0] - 2026-03-26

### Changed
- Update parent from 5.19.4 to 5.20.0
- update jeap-spring-boot-vault-starter from 20.4.0 to 20.5.0
- update jeap-spring-boot-roles-anywhere-starter from 1.22.0 to 1.23.0
- update jeap-messaging from 12.4.0 to 12.5.0
- update jeap-crypto from 6.4.0 to 6.5.0

## [5.4.0] - 2026-03-23

### Changed
- Update parent from 5.19.3 to 5.19.4
- update jeap-spring-boot-roles-anywhere-starter from 1.21.0 to 1.22.0
- update jeap-crypto from 6.3.0 to 6.4.0
- update jeap-messaging from 12.3.0 to 12.4.0
- update jeap-spring-boot-vault-starter from 20.3.0 to 20.4.0

## [5.3.0] - 2026-03-18
### Changed
- update jeap-messaging from 12.2.0 to 12.3.0
- update jeap-crypto from 6.2.0 to 6.3.0
- update jeap-spring-boot-vault-starter from 20.2.0 to 20.3.0
- Added an eIAM claim set converter that can adapt eIAM-issued access tokens for jeap security.

## [5.2.0] - 2026-03-17
### Changed
- update jeap-messaging from 12.1.0 to 12.2.0
- update jeap-crypto from 6.1.0 to 6.2.0
- update jeap-spring-boot-vault-starter from 20.1.0 to 20.2.0
- Added support for a different set of semantic role parts separators.

## [5.1.0] - 2026-03-12

### Changed
- Update parent from 5.19.2 to 5.19.3
- update jeap-spring-boot-roles-anywhere-starter from 1.20.0 to 1.21.0
- update jeap-crypto from 6.0.0 to 6.1.0
- update jeap-messaging from 12.0.0 to 12.1.0
- update jeap-spring-boot-vault-starter from 20.0.0 to 20.1.0

## [5.0.0] - 2026-03-11
### Changed
    - Support for reactive
- update jeap-messaging from 11.18.0 to 12.0.0
-  Breaking Change
- **Removed**
- update jeap-crypto from 5.16.0 to 6.0.0

## [4.19.0] - 2026-03-10

### Changed
- Update parent from 5.19.0 to 5.19.2
- update jeap-spring-boot-roles-anywhere-starter from 1.19.0 to 1.20.0
- update jeap-crypto from 5.15.0 to 5.16.0
- update jeap-messaging from 11.17.0 to 11.18.0
- update jeap-spring-boot-vault-starter from 19.15.0 to 19.16.0

## [4.18.0] - 2026-03-02

### Changed
- Update parent from 5.18.0 to 5.19.0
- update jeap-spring-boot-roles-anywhere-starter from 1.18.0 to 1.19.0
- update jeap-crypto from 5.14.0 to 5.15.0
- update jeap-messaging from 11.16.0 to 11.17.0
- update jeap-spring-boot-vault-starter from 19.14.0 to 19.15.0

## [4.17.0] - 2026-02-25
### Changed
- update jeap-messaging from 11.15.1 to 11.16.0
- Update parent from 5.17.1 to 5.18.0
- update jeap-spring-boot-roles-anywhere-starter from 1.17.0 to 1.18.0
- update jeap-spring-boot-vault-starter from 19.13.0 to 19.14.0
- update jeap-crypto from 5.13.0 to 5.14.0

## [4.16.0] - 2026-02-25

### Changed
- Update parent from 5.17.1 to 5.18.0
- Improved template path resolution in the annotation processor for robust, cross-platform path handling and avoids issues with illegal characters in file paths.
- update jeap-messaging from 11.15.0 to 11.15.1

## [4.15.0] - 2026-01-27

### Changed
- Update parent from 5.17.0 to 5.17.1
- update jeap-spring-boot-vault-starter from 19.12.0 to 19.13.0
- update jeap-spring-boot-roles-anywhere-starter from 1.16.0 to 1.17.0
- update jeap-messaging from 11.14.0 to 11.15.0
- update jeap-crypto from 5.12.0 to 5.13.0

## [4.14.0] - 2026-01-26
### Changed
- update jeap-messaging from 11.13.0 to 11.14.0
- added ErrorHandlingTargetFilter to filter out messages not intended for the consuming service (Header: jeap_eh_target_service)

## [4.13.0] - 2026-01-23
### Changed
- update jeap-messaging from 11.12.0 to 11.13.0
- remove v from tag version in comparison of jeap-messaging-avro-maven-plugin GitClient

## [4.12.0] - 2026-01-21
### Changed
- update jeap-messaging from 11.11.0 to 11.12.0
- update jeap-crypto from 5.11.0 to 5.12.0
- update jeap-spring-boot-vault-starter from 19.11.0 to 19.12.0
- Removed X-XSS-Protection header as recommended in https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Headers/X-XSS-Protection

## [4.11.0] - 2026-01-20
### Changed
- update jeap-messaging from 11.10.0 to 11.11.0
- update jeap-crypto from 5.10.0 to 5.11.0
- update jeap-spring-boot-vault-starter from 19.10.0 to 19.11.0
- Default server.forward-headers-strategy to NATIVE

## [4.10.0] - 2026-01-16
### Changed
  Enable via the `jeap.health.metric.contributor-metrics.enabled` property.
- update jeap-messaging from 11.9.0 to 11.10.0
- update jeap-crypto from 5.9.0 to 5.10.0
- update jeap-spring-boot-vault-starter from 19.9.0 to 19.10.0
- Added support for exposing additional metrics about application health contributors.

## [4.9.0] - 2026-01-16
### Changed
- update jeap-messaging from 11.8.1 to 11.9.0
- AvroMessageBuilder now validates the presence of the `variant` field in the message type before setting it, throwing an exception if it is undefined.

## [4.8.0] - 2026-01-14

### Changed
- Update parent from 5.16.8 to 5.17.0
- update jeap-messaging from 11.7.0 to 11.8.1
- update commons-io from 2.20.0 to 2.21.0

## [4.7.0] - 2026-01-07

### Changed
- Update parent from 5.16.7 to 5.16.8
- update jeap-spring-boot-roles-anywhere-starter from 1.14.0 to 1.15.0
- update jeap-crypto from 5.7.0 to 5.8.0
- update jeap-messaging from 11.6.0 to 11.7.0
- update jeap-spring-boot-vault-starter from 19.7.0 to 19.8.0

## [4.6.0] - 2025-12-22

### Changed
- Update parent from 5.16.6 to 5.16.7
- update jeap-spring-boot-roles-anywhere-starter from 1.13.0 to 1.14.0
- update jeap-crypto from 5.6.0 to 5.7.0
- update jeap-messaging from 11.5.0 to 11.6.0
- update jeap-spring-boot-vault-starter from 19.6.0 to 19.7.0

## [4.5.0] - 2025-12-19

### Changed
- Update parent from 5.16.5 to 5.16.6
- update jeap-spring-boot-vault-starter from 19.5.0 to 19.6.0
- update jeap-spring-boot-roles-anywhere-starter from 1.12.0 to 1.13.0
- update jeap-messaging from 11.4.0 to 11.5.0
- update jeap-crypto from 5.5.0 to 5.6.0

## [4.4.0] - 2025-12-17

### Changed
- Update parent from 5.16.4 to 5.16.5
- update jeap-spring-boot-roles-anywhere-starter from 1.11.0 to 1.12.0
- update jeap-crypto from 5.4.1 to 5.5.0
- update jeap-messaging from 11.3.1 to 11.4.0
- update jeap-spring-boot-vault-starter from 19.4.1 to 19.5.0

## [4.3.1] - 2025-12-16
### Changed
- update jeap-messaging from 11.3.0 to 11.3.1
- update jeap-crypto from 5.4.0 to 5.4.1
- update jeap-spring-boot-vault-starter from 19.4.0 to 19.4.1
- Fix logback warnings due to deprecated features being used in the configuration

## [4.3.0] - 2025-12-15

### Changed
- Update parent from 5.16.3 to 5.16.4
- update jeap-spring-boot-roles-anywhere-starter from 1.10.0 to 1.11.0
- update jeap-crypto from 5.3.0 to 5.4.0
- update jeap-messaging from 11.2.0 to 11.3.0
- update jeap-spring-boot-vault-starter from 19.3.0 to 19.4.0

## [4.2.0] - 2025-12-08

### Changed
- Update parent from 5.16.1 to 5.16.3
  
- Update parent from 5.16.2 to 5.16.3
- update jeap-spring-boot-vault-starter from 19.2.0 to 19.3.0
- update jeap-messaging from 11.1.0 to 11.2.0
- update jeap-spring-boot-roles-anywhere-starter from 1.8.0 to 1.10.0
- update jeap-crypto from 5.1.0 to 5.3.0

## [4.1.0] - 2025-12-04

### Changed
- Update parent from 5.16.0 to 5.16.1
  
- update jeap-crypto from 5.0.0 to 5.1.0
- update jeap-spring-boot-vault-starter from 19.0.0 to 19.1.0
- update jeap-messaging from 11.0.0 to 11.1.0
- update jeap-spring-boot-roles-anywhere-starter from 1.7.0 to 1.8.0

## [4.0.0] - 2025-12-03
### Changed
- update jeap-messaging from 10.3.0 to 11.0.0
- update jeap-crypto from 4.5.0 to 5.0.0
- update jeap-spring-boot-vault-starter from 18.5.0 to 19.0.0
-  Breaking Change
    - **Removed**
      - jeap-spring-boot-cloud-autoconfig-starter
      - jeap-spring-boot-config-starter
      - other cloudfoundry specifics


## [3.3.0] - 2025-12-01
### Changed
- update jeap-messaging from 10.2.0 to 10.3.0
- Use fully qualified name of avro schema record when determining Glue schema names


## [3.2.0] - 2025-11-28

### Changed
- Update parent from 5.15.1 to 5.16.0
  
- update jeap-crypto from 4.4.0 to 4.5.0
- update jeap-spring-boot-vault-starter from 18.4.0 to 18.5.0
- update jeap-messaging from 10.1.0 to 10.2.0
- update jeap-spring-boot-roles-anywhere-starter from 1.6.0 to 1.7.0

## [3.1.0] - 2025-11-14
### Changed
- update jeap-messaging from 10.0.1 to 10.1.0
- update jeap-crypto from 4.3.0 to 4.4.0
- update jeap-spring-boot-vault-starter from 18.3.0 to 18.4.0
- Update aws-advanced-jdbc-wrapper from 2.5.4 to 2.6.6


## [3.0.1] - 2025-11-14
### Changed
- update jeap-messaging from 10.0.0 to 10.0.1
- Fix parsing of boolean decryption properties in JeapGlueAvroDeserializer


## [3.0.0] - 2025-11-13
### Changed
- update jeap-messaging from 9.4.0 to 10.0.0
- Support Nifi-compatible decryption of messages in the Glue deserializer
- Remove legacy encryption in serializers
- Remove CustomKafkaAvroSerializerConfig as it no longer contains any custom properties. Use KafkaAvroSerializerConfig
  for confluent schema registry configuration directly if necessary.


## [2.4.0] - 2025-11-12

### Changed
- Update parent from 5.15.0 to 5.15.1
  
- update jeap-crypto from 4.2.0 to 4.3.0
- update jeap-spring-boot-vault-starter from 18.2.0 to 18.3.0
- update jeap-messaging from 9.3.1 to 9.4.0
- update jeap-spring-boot-roles-anywhere-starter from 1.5.0 to 1.6.0

## [2.3.1] - 2025-10-30
### Changed
- update jeap-messaging from 9.3.0 to 9.3.1
- Fixed NullpointerException when signatureMetricsService not set 


## [2.3.0] - 2025-10-02

### Changed
- Update parent from 5.14.0 to 5.15.0
- update jeap-messaging from 9.2.0 to 9.3.0
- update commons-io from 2.19.0 to 2.20.0

## [2.2.0] - 2025-09-26
### Changed
- update jeap-messaging from 9.1.1 to 9.2.0
- allow non jEAP messages, when property jeap.messaging.authentication.subscriber.allowNonJeapMessages=true is set


## [2.1.1] - 2025-09-26
### Changed
- update jeap-messaging from 9.1.0 to 9.1.1
- Instantiating the signature verifier when require-signature set to false
- Check signature if certificate is available, and headers are set
- No exception is thrown when signatureRequired is set to false and certificate is not available on the consumer side


## [2.1.0] - 2025-09-19

### Changed
- Update parent from 5.13.0 to 5.14.0
- update jeap-spring-boot-vault-starter from 18.0.0 to 18.1.0
- update jeap-spring-boot-roles-anywhere-starter from 1.3.0 to 1.4.0
  
- update jeap-messaging from 9.0.2 to 9.1.0
- update jeap-crypto from 4.0.0 to 4.1.0

## [2.0.2] - 2025-09-11
### Changed
- update jeap-messaging from 9.0.1 to 9.0.2
- Send headers to error service sender also in the case of failed deserialization


## [2.0.1] - 2025-09-03
### Changed
- update jeap-messaging from 9.0.0 to 9.0.1
- Ignoring the bootstrap.properties and bootstrap.yaml files when looking for an application name in the
  message contract annotation processor, as such configurations are no longer supported by jEAP.


## [2.0.0] - 2025-09-02
### Changed
- update jeap-messaging from 8.57.1 to 9.0.0
- update jeap-crypto from 3.28.0 to 4.0.0
- update jeap-spring-boot-vault-starter from 17.43.0 to 18.0.0
- Support for the Spring Cloud bootstrap context mechanism has been removed. Use the spring.config.import mechanism
  instead for your (external) microservice configuration. 


## [1.19.0] - 2025-09-02
### Changed
- update jeap-messaging from 8.56.1 to 8.57.1
- The GenericRecordDataDeserializer is now only available without signature check, which is now also removed from props


## [1.18.1] - 2025-08-29
### Changed
- update jeap-messaging from 8.56.0 to 8.56.1
- The GenericRecordDataDeserializer is now only available without signature check
- Better logging when signature verification fails


## [1.18.0] - 2025-08-27

### Changed
- Read variant from incoming messages and include it as part of the FQN of event/command observations
 
## [1.17.0] - 2025-08-26

### Changed
- Update parent from 5.12.1 to 5.13.0
  
- update jeap-crypto from 3.26.0 to 3.27.0
- update jeap-spring-boot-vault-starter from 17.41.0 to 17.42.0
- update jeap-messaging from 8.55.0 to 8.56.0
- update jeap-spring-boot-roles-anywhere-starter from 1.2.0 to 1.3.0

## [1.16.0] - 2025-08-22
### Changed
- update jeap-messaging from 8.54.0 to 8.55.0
- Added a new optional field 'variant' to interface MessageType
- Updated Domain Event and Command version to 1.3.0 to include the new 'variant' field


## [1.15.0] - 2025-08-14

### Changed
- Update parent from 5.12.0 to 5.12.1
- update jeap-spring-boot-vault-starter from 17.40.1 to 17.41.0
- update jeap-spring-boot-roles-anywhere-starter from 1.1.1 to 1.2.0
  
- update jeap-messaging from 8.53.1 to 8.54.0
- update jeap-crypto from 3.25.1 to 3.26.0

## [1.14.1] - 2025-08-08
### Changed
- update jeap-messaging from 8.53.0 to 8.53.1
- update jeap-crypto from 3.25.0 to 3.25.1
- update jeap-spring-boot-vault-starter from 17.40.0 to 17.40.1
- Make feature-policy header configurable in jeap-spring-boot-web-config-starter


## [1.14.0] - 2025-08-05

### Changed
- Update parent from 5.11.0 to 5.12.0
- updated springdoc-openapi from 2.8.6 to 2.8.9
- update jeap-spring-boot-roles-anywhere-starter from 1.0.0 to 1.1.1
- update commons-compress from 1.27.1 to 1.28.0
- update jeap-crypto from 3.24.3 to 3.25.0
- update jeap-spring-boot-vault-starter from 17.39.3 to 17.40.0
- update jeap-messaging from 8.52.0 to 8.53.0
- updated logstash from 8.0 to 8.1
  
- updated wiremock from 3.12.1 to 3.13.1

## [1.13.0] - 2025-07-24
### Changed
- update jeap-messaging from 8.51.3 to 8.52.0
- Added jeap-spring-boot-roles-anywhere-starter support for aws msk


## [1.12.3] - 2025-07-09
### Changed
- update jeap-messaging from 8.51.2 to 8.51.3
- update jeap-crypto from 3.24.2 to 3.24.3
- update jeap-spring-boot-vault-starter from 17.39.2 to 17.39.3
- switch from deprecated org.springframework.boot.autoconfigure.security.oauth2.client.servlet.OAuth2ClientAutoConfiguration to org.springframework.boot.autoconfigure.security.oauth2.client.OAuth2ClientAutoConfiguration


## [1.12.2] - 2025-07-09
### Changed
- update jeap-messaging from 8.51.1 to 8.51.2
- update jeap-crypto from 3.24.1 to 3.24.2
- update jeap-spring-boot-vault-starter from 17.39.1 to 17.39.2
- ServletRequestSecurityTracer now properly handles non-REST requests (e.g., SOAP) by falling back to the request URI when the REST HandlerMapping pattern is not available.


## [1.12.1] - 2025-07-07
### Changed
- update jeap-messaging from 8.51.0 to 8.51.1
- update jeap-crypto from 3.24.0 to 3.24.1
- update jeap-spring-boot-vault-starter from 17.39.0 to 17.39.1
- Make sure JeapPostgreSQLAWSDataSourceAutoConfig is evaluated before Spring's DataSourceAutoConfiguration to avoid
  DataSource bean conflicts.


## [1.12.0] - 2025-07-04

### Changed
- Update parent from 5.10.2 to 5.11.0
- update jeap-spring-boot-vault-starter from 17.38.0 to 17.39.0
- update protobuf-java from 4.30.2 to 4.31.1
- update maven.api from 3.9.9 to 3.9.10
- update testcontainers from 1.21.0 to 1.21.3
- update jeap-crypto from 3.23.0 to 3.24.0
- update org.eclipse.jgit from 7.2.0.202503040940-r to 7.3.0.202506031305-r
- update jeap-messaging from 8.49.1 to 8.51.0
- update guava-testlib from 31.1-jre to 33.4.8-jre
- update schema-registry-serde from 1.1.23 to 1.1.24
- update avro-serializer from 7.9.0 to 7.9.2

## [1.11.1] - 2025-06-30
### Changed
- update jeap-messaging from 8.49.0 to 8.49.1
- The logging in the MessageTypeRegistryVerifierMojo now respects the Maven logging configuration.


## [1.11.0] - 2025-06-30
### Changed
- update jeap-messaging from 8.47.1 to 8.49.0
- Support for privileged producer in message signature validation (for mirrormaker)


## [1.10.1] - 2025-06-19
### Changed
- update jeap-messaging.version from 8.47.0 to 8.47.1
- Fix bug in message signing verifier, where certificate common and service name were twisted 


## [1.10.0] - 2025-06-18

### Changed
- Update parent from 5.10.1 to 5.10.2
- update jeap-spring-boot-vault-starter.version from 17.37.0 to 17.38.0
- update jeap-messaging.version from 8.46.0 to 8.47.0
- update jeap-crypto.version from 3.22.1 to 3.23.0

## [1.9.0] - 2025-06-18
### Changed
- update jeap-messaging.version from 8.45.0 to 8.46.0
- Overwrite commons-io version (2.11.0) from spring-kafka-test 3.3.6 with 2.19.0 (CVE-2024-47554)
- Overwrite commons-beanutils version (1.9.4) from spring-kafka-test 3.3.6 with 1.11.0 (CVE-2025-48734)


## [1.8.0] - 2025-06-17

### Changed
- Update parent from 5.10.0 to 5.10.1
- Update because to upload (central-publish) didn't work properly
- update jeap-messaging.version from 8.44.0 to 8.45.0
- update jeap-crypto.version from 3.21.0 to 3.22.1

## [1.7.1] - 2025-06-13

### Changed

- Avoid recording duplicate actions
- Limit the amount of recorded reactions to a certain amount for resilience reasons

## [1.7.0] - 2025-06-13

### Changed
- Update parent from 5.9.0 to 5.10.0
- update jeap-spring-boot-vault-starter.version from 17.35.0 to 17.36.0
- update jeap-messaging.version from 8.43.0 to 8.44.0
- update jeap-crypto.version from 3.20.0 to 3.21.0

## [1.6.0] - 2025-06-13
### Changed
- update jeap-messaging.version from 8.42.0 to 8.43.0
Moved jeap-messaging-outbox to its own repository.
Moved jeap-messaging-sequential-inbox to its own repository.


## [1.5.0] - 2025-06-12
### Changed
- update jeap-messaging.version from 8.41.0 to 8.42.0
- update jeap-crypto.version from 3.19.0 to 3.20.0
- update jeap-spring-boot-vault-starter.version from 17.34.0 to 17.35.0
- security-starter-test: removed spring-security-rsa dependency as its functionality is now included in spring-security


## [1.4.0] - 2025-06-12
### Changed
- Reactions now group multiple actions occuring during a single trigger together.

## [1.3.0] - 2025-06-10
### Changed
- update jeap-messaging.version from 8.40.0 to 8.41.0
- The main branch name used by the MessageTypeRegistryVerifier plugin is now configurable. Defaults to 'master'.


## [1.2.0] - 2025-06-05
### Changed
- update jeap-messaging.version from 8.39.0 to 8.40.0
- Update parent from 5.8.1 to 5.9.0
- update jeap-crypto.version from 3.17.0 to 3.18.0
- Update parent from 5.8.1 to 5.9.0
- Project Name now required for uploads to Maven Central
- update jeap-crypto.version from 3.18.0 to 3.19.0
- update jeap-spring-boot-vault-starter.version from 17.32.0 to 17.34.0
- Update parent from 5.8.1 to 5.9.0

## [1.1.0] - 2025-06-04

### Changed
- Update parent from 5.8.1 to 5.9.0
- update jeap-messaging.version from 8.37.0 to 8.39.0
- SequentialInbox: Prevent parallel execution of housekeeping methods using SchedulerLock. Ensure the shedlock table exists if ShedLock is not already configured.

## [1.0.0] - 2025-05-28

### Changed

- Release 1.0.0 (no changes)

## [0.3.0] - 2025-05-26

### Changed

- Update parent from 5.8.0 to 5.8.1

## [0.2.5] - 2025-05-23

### Changed

- Verify that system name is set so that reaction events can be published

## [0.2.4] - 2025-05-23

### Changed

- Fixed service name in ReactionsObservedEvent

## [0.2.3] - 2025-05-23

### Changed

- Optimized ReactionsObservedEvent idempotence ID generation

## [0.2.2] - 2025-05-23

### Changed

- Filter MessageProcessingFailedEvents when recording reactions

## [0.2.1] - 2025-05-14

### Added

- Submit topic name as a property of identified messaging reactions

## [0.2.0] - 2025-04-30

### Added

- Observe reactions for events and commands consumed from / produced to kafka

## [0.1.0] - 2025-04-30

### Changed

- Update parent from 5.7.1 to 5.8.0

## [0.0.2] - 2025-04-23

### Added

- Reaction identified event producer

## [0.0.1] - 2025-04-03

### Added

- Initial library skeleton
