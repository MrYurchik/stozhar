# Architecture Decision Records

Any change to a fixed project decision (stack, storage, licensing, product
shape, safety policy) requires an ADR here and explicit owner approval.
Ordinary implementation details do not need an ADR.

## Naming and format

- File name: `NNNN-short-english-title.md` (for example
  `0001-use-mapsforge-for-offline-maps.md`).
- Copy [`template.md`](template.md), fill in status, context, decision,
  alternatives and consequences.
- Statuses: `proposed`, `accepted`, `rejected`, `superseded by NNNN`.

## Process

1. Open a PR with the proposed ADR.
2. The owner approves or rejects; the reviewer checks consistency with the
   plan and existing ADRs.
3. On approval, set status to `accepted`, update `docs/wiki/decisions.md` and
   apply the decision in code/docs.

## Index

_No ADRs recorded yet._
