# common-testcontainers

Shared Testcontainers helpers used by this repository's integration tests.

## Testcontainers 2.x coordinates

This line uses **Testcontainers 2.0.2**. Artifact IDs were renamed from the 1.x layout:

| Purpose | 2.x artifactId |
|---|---|
| Core | `testcontainers` |
| JUnit Jupiter | `testcontainers-junit-jupiter` |
| Elasticsearch | `testcontainers-elasticsearch` |
| Toxiproxy | `testcontainers-toxiproxy` |

Prefer depending on **`common-testcontainers`** (test scope) instead of declaring legacy 1.x coordinates such as `junit-jupiter` / `elasticsearch` under `org.testcontainers` directly.

Parent BOM also pins `jackson-annotations` 2.15.4 and `commons-lang3` 3.17.0 so Testcontainers 2.x works on Boot 3.0.x classpaths (GHA / Docker Engine 29).
