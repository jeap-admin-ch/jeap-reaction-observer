# Reporting by HTTP

With the transport `http`, an instance sends the reactions it observes as **reaction reports** to the ingestion
API of the Reaction Observer Service, without Kafka. The reporter is in the module
`jeap-reaction-observer-http-reporter`, which the starter brings. How the transport is chosen is described in
[Reporting transport](reporting-transport.md).

It requires a Reaction Observer Service of version 15.0.0 or later, which has the ingestion API.

## Configuration

```yaml
spring:
  application:
    name: jme-ros-order-service           # the component the reactions are reported for
  security:
    oauth2:
      client:
        registration:
          reaction-observer:
            client-id: jme-ros-order-service
            client-secret: ${REACTION_OBSERVER_CLIENT_SECRET}
            authorization-grant-type: client_credentials
            provider: keycloak
        provider:
          keycloak:
            issuer-uri: https://keycloak.example.ch/auth/realms/system
jeap:
  reaction:
    observer:
      reporting:
        transport: http                   # only needed if the service uses jEAP Messaging
        http:
          url: https://reaction-observer.example.ch/reaction-observer-service
          client-registration-id: reaction-observer
```

| Property | Default | Description |
|---|---|---|
| `jeap.reaction.observer.reporting.http.url` | - | URL of the Reaction Observer Service, including its context path. Required. An explicit port must be between 1 and 65535. It must not contain user info: the URL is logged at startup. An `http` URL to another host than a loopback address is warned about at startup: the reports and their access token would go unencrypted |
| `jeap.reaction.observer.reporting.http.client-registration-id` | - | Id of the OAuth2 client registration (grant type `client_credentials`) the reports are authenticated with. Required |
| `jeap.reaction.observer.reporting.http.system-name` | component up to its first `-` | The system the reactions are reported for, e.g. `jme` for `jme-ros-order-service`. Set it if the name of the component does not start with the name of its system |
| `jeap.reaction.observer.reporting.http.max-body-size` | `8MB` | Largest body of a report. Must not be larger than what the Reaction Observer Service (`jeap.reaction.observer.service.ingestion.max-report-size`, `8MB`) and the ingress in front of it accept |
| `jeap.reaction.observer.reporting.http.attempt-timeout` | `60s` | How long one attempt may take until the response. An attempt that first has to fetch an access token may take twice as long: the token endpoint has the same timeout |
| `jeap.reaction.observer.reporting.http.connect-timeout` | `2s` | How long establishing a connection to the service or to the token endpoint may take |
| `jeap.reaction.observer.reporting.http.shutdown-timeout` | `5s` | How long the last attempt at shutdown may take |

- The client registration comes from the OAuth2 client of Spring Boot, which the service brings, e.g. with
  `jeap-spring-boot-security-starter` or `jeap-spring-boot-security-client-starter`. The starter of the Reaction
  Observer does not bring it: it would bring the security auto-configuration of Spring Boot, which secures a web
  service without a security configuration of its own.
- The component is `spring.application.name`. The client needs the role `<system>_@reactions_#report` of the
  Reaction Observer Service; its roles `read` and `write` do not allow reporting.
- The settings are checked at the start of the service: a missing or invalid setting fails the start with the name
  of the property. This includes the system and the component, which the Reaction Observer Service would otherwise
  reject in every report: not blank, at most 1024 characters, the component at most 1024 bytes in UTF-8.
- The interval of the reports is `jeap.reaction.observer.events.observed-event-rate-seconds` (5 minutes by default),
  the same as with Kafka. See [Configuration reference](configuration.md).

## What is sent

Each closed interval in which reactions were counted is sent as a report: `PUT
<url>/ingestion-api/reaction-reports/<reportId>`, with a new report id (a UUID version 7) for every interval. An
interval without counts is not sent.

- An entry per counted reaction: its id, its count and the reaction model version. The ids are the same as in the
  events of the transport `kafka`.
- The definition of the reaction (trigger and actions) goes with the count until a report with it is confirmed with
  `204`. After that only the count is sent. The instance forgets which definitions it has reported every
  reidentification period (`jeap.reaction.observer.reidentification-period`, the first one of a random length) and
  at a restart, and sends them again then.
- A definition carries `identifiedAt`, the time the instance identified the reaction, as the event
  `reaction-identified-event` does; the Reaction Observer Service stores it for a reaction it does not know yet. If the
  time is not known, e.g. after the instance forgot its reported definitions, or because the interval was closed right
  after the identification, before the reporter learned its time, the definition is sent without it, and the
  Reaction Observer Service stores the time it receives it. While the reporter is busy, at most 4096 distinct
  reaction ids wait with their first identification time. Further times are omitted, not the definitions or counts.
- A report is at most `max-body-size` large. An interval whose entries do not fit into one report is sent as several
  reports with the same timeframe, each with its own report id. An entry that does not fit into a report on its own
  is dropped and counted as `too_large`.

The reports are sent in the background, by a thread of their own. The requests of the reporter and its token
requests are not observed: they create no reactions and no coarse actions.

## Responses and repetitions

Only `204` is success. A report is repeated unchanged, with the same report id, so that the Reaction Observer Service
counts it once.

| Response | What the reporter does |
|---|---|
| `204` | Done; the definitions of the report count as reported |
| No connection, timeout, `408`, `500`, `502`, `504`, and `429`/`503` without a usable `Retry-After` | Repeats the report after 1, 2, 4 ... seconds (at most 60) plus a jitter, as long as a whole attempt fits before the next interval is closed |
| `429`/`503` with `Retry-After` (seconds or an HTTP date) | Sends no report before then, also not one of a later interval: at least the backoff, at most 15 minutes, plus a jitter of up to 10 seconds. If the next attempt would not end before the next interval, it waits for that interval |
| `401` | Fetches a new token once and repeats; a second `401` discards the report (`unauthorized`) |
| `413` | Discards the report (`too_large`) |
| `409` | Discards the report: another report with this id is stored (`unexpected_status`) |
| Any other, e.g. `200`, `202`, a redirect, `400`, `403`, `404` | Discards the reports of the interval (`unexpected_status`); `404` indicates a Reaction Observer Service without the ingestion API |

The reporter acts on the status and headers without waiting for the response body, even for an error.
Redirects are not followed, and the HTTP client repeats nothing on its own. The rules apply as well when the
response comes from a proxy or an ingress. Failures are logged as a warning at most once a minute, and the recovery
once.

## Delivery

The transport `http` delivers less reliably than Kafka, deliberately: the reporter keeps one interval at most.

- When an interval is closed while the reports of the one before are not confirmed yet, those are discarded
  (`superseded`). So is an interval that is closed while a request is still running and is replaced by the next
  one before the reporter takes it: at most one closed interval waits. During an outage of the Reaction Observer
  Service, the memory does not grow, and the intervals of the outage are not sent afterwards.
- When the scheduler stops, the interval closed last is sent once, without repetition, within `shutdown-timeout`; not at all while
  a `Retry-After` is in effect (`shutdown`). A `429` or `503` with `Retry-After` to one of its reports stops the
  sending of the remaining ones. Destroying the context does not send the interval again. If the process is killed,
  the counts of the current interval are lost.
- After a timeout it is unknown whether the Reaction Observer Service stored the report: a discarded report is one that
  is not confirmed, not necessarily one that is lost.

## Metrics

| Metric | Description |
|---|---|
| `jeap.reaction.observer.reports{result}` | Attempts to send a report, by result: `success` or `failed` |
| `jeap.reaction.observer.reports.discarded{reason}` | Reports discarded without confirmation, by reason: `superseded`, `too_large`, `unauthorized`, `unexpected_status`, `shutdown` |

The metrics are published if the service has a Micrometer `MeterRegistry`.

## Related

- [Reporting transport](reporting-transport.md)
- [Configuration reference](configuration.md)
- [How it works](how-it-works.md)
