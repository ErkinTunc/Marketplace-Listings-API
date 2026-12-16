# Team contributions

[Project overview](../README.md) | [Developer guide](developer-guide.md) | [Testing guide](testing-guide.md)

M1 Middleware, UCA / ISIMA. The tables show our agreed task allocation and links to the implementation history. Responsibilities are not claims of exclusive authorship. Integration and testing were shared.

## TP2 Messaging - Task allocation

### Erkin Tunc Boya - Producer & API

| Step | Responsibility | Evidence |
| --- | --- | --- |
| 3a | REST API, validation, PostgreSQL and RabbitTemplate publication | [Storage #9](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/9), [Producer #10](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/10) |
| 3b | Conversation retrieval and Spring Security | [PR #11](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/11) |
| 6 | RabbitMQ error handling (HTTP 503) | [PR #12](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/12) |
| 8a (bonus) | Transactional outbox producer, 202 PENDING during outages | [PR #13](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/13) |
| 8b (bonus) | Scheduled retry, atomic claim and concurrent poller handling | [PR #14](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/14) |

### Oumaima Bougrine - RabbitMQ & Consumer

| Step | Responsibility | Evidence |
| --- | --- | --- |
| 1 | Docker Compose and Spring AMQP | Shared integration; see Docker commit below |
| 2 | Exchanges, queues, bindings and routing keys | [Topology commit](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/4cbbfdad6c2ccc2de0d0e5f595958fa3c91068e6) |
| 4 | RabbitListener, persistence and delivery tracking | [Consumer commit](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/1b490112c4d1a3e206401b5099d951ee82fb99a0) |
| 5 | Dead-letter exchange, queue and invalid payload handling | [Topology](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/4cbbfdad6c2ccc2de0d0e5f595958fa3c91068e6), [Consumer](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/1b490112c4d1a3e206401b5099d951ee82fb99a0) |
| 7 (bonus) | Idempotency, at-least-once delivery and redelivery | [Idempotency commit](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/a58c74d93c445e12114a3287dd7c23714625ed4e) |

### Together - Integration & Testing

- Validate TP1 CORE before starting messaging.
- Work on separate Git branches and review code.
- Test with Bruno, RabbitMQ Management and Adminer.
- Step 9: smoke test, Maven build and documentation.
- Complete CORE before BONUS.

Erkin also contributed the [Docker integration](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/23935a725e7a6522a7d148d7c22b35c181eb693f) and [separate Bruno collections](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/fb8fba3badf0dbf6459e4c26db3f47a84d0e1e2b). Step 9 is a shared responsibility, not a completed verification claim.

## TP1 Listings - Task allocation

| Developer | Contribution | Evidence |
| --- | --- | --- |
| Erkin | Listing creation, validation and persistence | [PR #1](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/1) |
| Erkin | Search, sorting, pagination and ownership | [PR #2](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/2), [PR #3](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/3) |
| Erkin | V2 schema and metrics | [PR #4](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/4), [PR #5](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/5) |
| Erkin | Geocoding, optional-field preservation and refactoring | [PR #7](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/7) |
| Erkin | Documentation and integration | [PR #6](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/6), [PR #8](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/8) |
| Oumaima | Accounts, authentication and initial listing model | [Accounts](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/6a886c0d1857393cdf6e6d295a6f5d6a9d683c95), [History](https://github.com/ErkinTunc/Marketplace-Listings-API/commits/main/) |
| Oumaima | Read, update and delete | [Read](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/b0696ff66da0afafd6c968778745ab69890c63e5), [Update/Delete](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/d9b47e45ae40efb268a7fb33627cd38cd0a2ac97) |
| Oumaima | JSON/XML, version routing and V2 contracts | [XML](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/c3f64370849ed3cb5c07ea1db8705d0be0db08ff), [Versioning](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/3f096940f66a5706da4e75a75150cd62b86d2650), [V2](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/1e467973a98e51f3299305db64ae58c601712abb) |
| Oumaima | Distance search and pagination | [Commit](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/eb917ed8a74ac3628788aee3b74098f21958beae) |

Profiles: [Erkin](https://github.com/ErkinTunc) | [Oumaima](https://github.com/oumaima-bougrine)

For actual test results and outstanding checks, see [verification status](testing-guide.md#current-verification-status).
