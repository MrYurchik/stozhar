# PackVersion

> God node · 14 connections · `core/model/src/main/kotlin/ua/stozhar/core/model/PackVersion.kt`

**Community:** [PackVersion](PackVersion.md)

## Connections by Relation

### calls
- .installedPack() `EXTRACTED`
- .failedPack() `EXTRACTED`
- .`rejects invalid invariants`() `EXTRACTED`
- .`download over an installed version keeps old version and reports update`() `EXTRACTED`
- .`installed pack with different available version exposes update`() `EXTRACTED`
- .`installed pack with same version is up to date`() `EXTRACTED`
- .`not installed pack has no installed version and no update`() `EXTRACTED`
- .`accepts a full version descriptor`() `INFERRED`
- .`accepts optional fields and uppercase checksum`() `INFERRED`
- .`differsFrom compares version identity`() `INFERRED`
- .`rejects blank value negative size and malformed checksum`() `INFERRED`

### contains
- PackVersion.kt `EXTRACTED`

### references
- .pack() `EXTRACTED`
- .differsFrom() `EXTRACTED`

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*