# Team contributions

[Project overview](../README.md) | [Developer guide](developer-guide.md) | [Exercise](../exercise.md)

This is a two-person M1 Middleware project at UCA / ISIMA. We split the implementation by exercise step and share responsibility for testing and final delivery.

## Erkin Tunc Boya

| Step | Contribution | Evidence / status |
|---|---|---|
| 2a B/C | Create listings: REST endpoint, DTO validation and persistence | [PR #1](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/1) |
| 2e | Search by category and price, with database-side pagination | [PR #2](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/2) |
| 3 | Public reads, seller-only writes, ownership and hidden-listing rules | [PR #3](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/3) |
| 5 | Add seven nullable V2 columns and map them in the entity | [PR #4](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/4) |
| 8 | Count listing creations with Micrometer | [PR #5](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/5) |
| 7 (bonus) | External geocoding, timeouts and error handling | [Adapter and tests](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/b43c10701bcbb2976a657e5f20c20957c1e45fdd); service integration pending |

## Oumaima Bougrine

| Step | Contribution | Status |
|---|---|---|
| 1 | User accounts and authentication | Code on main |
| 2a A | JPA models and initial listing migration | Code on main |
| 2b, 2c, 2d | Read, update and delete listings | Code on main |
| 4 (bonus) | JSON and XML content negotiation | Code on main |
| 6a | API version routing and V1 deprecation | [Commit](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/3f096940f66a5706da4e75a75150cd62b86d2650) |
| 6b | V2 contract, field visibility and OpenAPI groups | [Commit](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/1e467973a98e51f3299305db64ae58c601712abb); acceptance pending |
| 9 (bonus) | Distance search | Not on main |

## Shared work

We use separate Git branches and pull requests for our changes. Both developers run Bruno tests, review integration behavior and take part in the final build and delivery (Step 10). Core requirements take priority over bonus features.

Status recorded on 15 December 2026 against main at `1e46797`. The presence of code or a merged pull request does not mean that the entire integrated test suite has passed.
