# Team contributions

[Project overview](../README.md) | [Developer guide](developer-guide.md) | [Exercise](../exercise.md)

We developed this API in pairs for the M1 Middleware course at UCA / ISIMA. We divided the exercise by feature and worked on integration and testing together. The links below identify the actual work in Git history.

## Erkin Tunc Boya

[GitHub profile](https://github.com/ErkinTunc)

| Step | Contribution | Evidence |
|---|---|---|
| 2a B/C | Created the listing endpoint with request validation, persistence and HTTP 201/Location. | [PR #1](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/1) |
| 2e | Added category and price search, sorting and database-side pagination. | [PR #2](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/2) |
| 3 | Enforced public reads, seller-only writes, ownership and hidden-listing rules. | [PR #3](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/3) |
| 5 | Added seven nullable V2 columns and mapped them in the entity. | [PR #4](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/4) |
| 8 | Registered the creation counter and updated it on successful saves. | [PR #5](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/5) |
| 7 (bonus) | Integrated Nominatim through a port and adapter, with timeouts, fallback and adapter tests. | [PR #7](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/7) |
| Integration | Fixed preservation of optional V2 fields, corrected Swagger pagination and refactored the listing service. | [PR #7](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/7) |
| Documentation | Organized the README, developer and testing guides. | [PR #6](https://github.com/ErkinTunc/Marketplace-Listings-API/pull/6) |

## Oumaima Bougrine

[GitHub profile](https://github.com/oumaima-bougrine)

| Step | Contribution | Evidence |
|---|---|---|
| 1 | User accounts and authentication. | [Commit](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/6a886c0d1857393cdf6e6d295a6f5d6a9d683c95) |
| 2a A | JPA models and initial listing migration. | [Implementation history](https://github.com/ErkinTunc/Marketplace-Listings-API/commits/main/) |
| 2b-2d | Read, update and delete listings. | [Read](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/b0696ff66da0afafd6c968778745ab69890c63e5), [Update/Delete](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/d9b47e45ae40efb268a7fb33627cd38cd0a2ac97) |
| 4 (bonus) | JSON and XML content negotiation. | [Commit](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/c3f64370849ed3cb5c07ea1db8705d0be0db08ff) |
| 6a | API version routing and V1 deprecation. | [Commit](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/3f096940f66a5706da4e75a75150cd62b86d2650) |
| 6b | V2 request/response contracts, private fields and OpenAPI groups. | [Commit](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/1e467973a98e51f3299305db64ae58c601712abb) |
| 9 (bonus) | V2 distance filtering, validation, closest-first sorting and pagination using Haversine. | [Commit](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/eb917ed8a74ac3628788aee3b74098f21958beae) |

## Shared work

We resolved integration conflicts to keep both distance search and Swagger pagination. We share responsibility for regression tests and Step 10 delivery.

All listed features are present in `main` at [99d12a0](https://github.com/ErkinTunc/Marketplace-Listings-API/commit/99d12a0c793121adc4971365cc9c3f91ae713d4a). For the distinction between implemented features and verified results, see [testing status](testing-guide.md#current-verification-status).
