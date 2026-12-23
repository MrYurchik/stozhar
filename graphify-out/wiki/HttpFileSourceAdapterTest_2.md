# HttpFileSourceAdapterTest

> God node · 18 connections · `core/sources/src/test/kotlin/ua/stozhar/core/sources/HttpFileSourceAdapterTest.kt`

**Community:** [HttpFileSourceAdapterTest](HttpFileSourceAdapterTest.md)

## Connections by Relation

### contains
- HttpFileSourceAdapterTest.kt `EXTRACTED`

### method
- .entry() `EXTRACTED`
- .`normalizes etags and parses http dates`() `EXTRACTED`
- .`sends if-modified-since for the last-modified signal`() `EXTRACTED`
- .`sends if-none-match and returns the installed version on 304`() `EXTRACTED`
- .`fails over to a mirror when the primary url fails`() `EXTRACTED`
- .`falls back to a range GET when HEAD is not allowed`() `EXTRACTED`
- .`falls back to last-modified when etag is absent`() `EXTRACTED`
- .`ignores malformed last-modified dates`() `EXTRACTED`
- .`normalizes weak etags when the update signal is etag`() `EXTRACTED`
- .`rejects 304 when no installed version is supplied`() `EXTRACTED`
- .`reports missing validators as a source check failure`() `EXTRACTED`
- .`returns etag version published date and size from HEAD`() `EXTRACTED`
- .setUp() `EXTRACTED`
- .`throws when every url fails`() `EXTRACTED`
- .`uses last-modified token when the update signal requires it`() `EXTRACTED`
- .tearDown() `EXTRACTED`

### references
- MockWebServer `EXTRACTED`

---

*Part of the graphify knowledge wiki. See [index](index.md) to navigate.*