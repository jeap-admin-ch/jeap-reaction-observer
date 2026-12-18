# Reporting transport

An instance reports the reactions it observes to the Reaction Observer Service by exactly one **transport**.
The observation, the reaction ids, the reaction model version and the counting are the same for every
transport: only the way to the Reaction Observer Service differs.

| Transport | What the instance sends | Requires |
|-----------|--------------------------|----------|
| `kafka`   | A `ReactionIdentifiedEvent` when it identifies a reaction, and a `ReactionsObservedEvent` with the counts of every interval in which reactions were counted | jEAP Messaging and the topics, see [Configuration](configuration.md) |
| `http`    | Not available yet in this version of the library | - |

## Choice of the transport

The transport is chosen with `jeap.reaction.observer.reporting.transport`. Usually nobody sets it:

| Situation | Transport |
|-----------|-----------|
| Not set, the service uses jEAP Messaging | `kafka`, as before |
| Not set, the service does not use jEAP Messaging | `http`; as long as the library has no reporter for it, the instance observes and counts its reactions but reports none, and logs this at startup |
| Set | The value set, also if jEAP Messaging is on the classpath |

- A service uses jEAP Messaging if `jeap-messaging-infrastructure-kafka` is on its classpath: jEAP Messaging
  configures itself whenever it is there.
- A value other than `kafka` or `http` fails the start of the service. So does `kafka` without jEAP Messaging,
  and `http` as long as the library has no reporter for it.
- There is no switching at runtime and no mirroring to a second transport.
- The interval of the counts (`jeap.reaction.observer.events.observed-event-rate-seconds`) and the
  reidentification period (`jeap.reaction.observer.reidentification-period`) apply to every transport.

At startup the instance logs its transport:

```
INFO Starting the reporting of the reactions every PT5M by kafka
```

## Component

The component an instance reports for is resolved by transport:

| Transport | Component |
|-----------|-----------|
| `kafka`   | `jeap.messaging.kafka.serviceName`, by default `spring.application.name`, as before |
| `http`    | `spring.application.name` |

A service that keeps `jeap.messaging.kafka.serviceName` at its default reports for the same component by both
transports.

## Modules

The core of the library runs without jEAP Messaging, Kafka and Avro: `jeap-reaction-observer-core`,
`jeap-reaction-observer-configuration` and `jeap-reaction-observer-core-autoconfigure`, which configures the
recording, the counting and the interval at which the counts are handed over to the reporter of the transport.
The reporter of the transport `kafka` is in `jeap-reaction-observer-events`. The starter brings all of them.

## Related

- [How it works](how-it-works.md)
- [Configuration reference](configuration.md)
