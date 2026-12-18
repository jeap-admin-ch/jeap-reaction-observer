# Getting started

This page shows how to add jEAP Reaction Observer to a Spring Boot service so that the service's
reactions to incoming messages and requests are observed and reported. For what the library actually records see
[How it works](how-it-works.md); for the broader context see
[System behaviour documentation](system-behaviour-documentation.md).

## 1. Add the starter

```xml
<dependency>
    <groupId>ch.admin.bit.jeap</groupId>
    <artifactId>jeap-reaction-observer-starter</artifactId>
</dependency>
```

The version is managed by the jEAP Spring Boot parent. Every service adds the same starter, with or without jEAP
Messaging. The starter pulls in the `core-autoconfigure`, `messaging`, `events`, `http` and `http-reporter` modules
with the `configuration` module they share, which register the Spring Boot auto-configuration. It does not bring jEAP
Messaging, Kafka, Avro or a schema registry: a service that uses jEAP Messaging brings it itself. The library is
enabled by default.

## 2. What the starter activates

Only what fits the service is active:

| Part | Active when |
|---|---|
| Core: recording, counting, reidentification | always, unless `jeap.reaction.observer.enabled` is not `true` |
| Observation of messages | the service uses jEAP Messaging |
| Outgoing HTTP requests as actions | reaction model version 2 and `RestClient` on the classpath, see [HTTP requests as actions](http-requests.md) |
| Incoming HTTP requests as triggers | reaction model version 2 in a servlet web application with Spring MVC, see [HTTP requests as triggers](http-triggers.md) |
| Reporting by Kafka | transport `kafka`: by default with jEAP Messaging |
| Reporting by HTTP | transport `http`: by default without jEAP Messaging |

The transport follows the service unless `jeap.reaction.observer.reporting.transport` is set, see
[Reporting transport](reporting-transport.md). Continue with section 3 for a service with jEAP Messaging and with
section 4 for a service without it.

## 3. A service with jEAP Messaging

A service that uses the starter with jEAP Messaging today needs no new configuration.

### Prerequisite: jEAP Messaging

The observer publishes its events through [jEAP Messaging](https://github.com/jeap-admin-ch/jeap-messaging),
so a working jEAP Messaging configuration is required. In particular `jeap.messaging.kafka.systemName`
and `serviceName` must be set, as they are used in the published events. The observer also reuses the
Kafka `JeapKafkaMessageCallback` hooks of jEAP Messaging to detect produced and consumed messages — no
business code changes are needed.

You do **not** need to declare message contracts for the reaction events; they are exempt from
contract validation in jEAP Messaging.

### Grant Kafka topic access

The service needs write access to the two reaction topics of your platform's Reaction Observer Service
instance, for example:

- `applicationplatform-reaction-identified`
- `applicationplatform-reactions-observed`

The `applicationplatform` prefix is specific to your Reaction Observer Service instance — ask the team
operating it for the correct topic names. Configure your Kafka broker to allow this write access.

### Configure the topics

The topic names are the only required observer configuration (see the full
[Configuration reference](configuration.md)):

```yaml
jeap:
  reaction:
    observer:
      enabled: true   # default; set to false e.g. in integration tests
      events:
        reaction-identified-topic: applicationplatform-reaction-identified
        reactions-observed-topic: applicationplatform-reactions-observed
```

If `jeap.reaction.observer.enabled` is `true` (the default) and the service reports by Kafka, both topic names are
mandatory; startup fails with a clear error otherwise.

## 4. A service without jEAP Messaging

A service without jEAP Messaging reports by HTTP to the ingestion API of the Reaction Observer Service. It observes
its HTTP requests, so it observes by reaction model version 2. Besides the starter, it needs:

- the OAuth2 client of Spring Boot with a client registration for client credentials, e.g. through
  `jeap-spring-boot-security-starter` or `jeap-spring-boot-security-client-starter`, and the role
  `<system>_@reactions_#report` of the Reaction Observer Service for its client;
- the URL of the Reaction Observer Service and the id of the client registration:

```yaml
jeap:
  reaction:
    observer:
      model-version: 2
      reporting:
        http:
          url: https://reaction-observer.example.ch/reaction-observer-service
          client-registration-id: reaction-observer
```

The system is the name of the component (`spring.application.name`) up to its first hyphen, unless
`jeap.reaction.observer.reporting.http.system-name` is set. A missing setting fails the start with the name of the
property. See [Reporting by HTTP](http-reporting.md).

## 5. Run your application

Start the service. The library tracks and reports the reactions automatically. When it is active you will see the
transport in the log, for example:

```
INFO Starting the reporting of the reactions every PT5M by kafka
```

## Related

- [How it works](how-it-works.md)
- [Configuration reference](configuration.md)
- [Reporting transport](reporting-transport.md)
- [Reporting by HTTP](http-reporting.md)
- [System behaviour documentation](system-behaviour-documentation.md)
