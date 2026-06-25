# OrderHive — Documentation index

Welcome. This folder contains everything you need to **understand**, **run**, **test**, and **extend** OrderHive — each topic in its own small focused file, written in plain English.

> Brand-new here? Start with [`01-WHAT-IS-ORDERHIVE.md`](01-WHAT-IS-ORDERHIVE.md), then jump to [`05-RUNNING-THE-PROJECT.md`](05-RUNNING-THE-PROJECT.md).

---

## Three domains, twelve focused docs

### Domain 1 — Understand & Set Up

| # | File | What's inside |
|---|---|---|
| 01 | [What is OrderHive?](01-WHAT-IS-ORDERHIVE.md) | The 60-second pitch — what it does, what it isn't, who it's for |
| 02 | [How it works (end-to-end flow)](02-HOW-IT-WORKS.md) | A story of one order, scene by scene, no jargon |
| 03 | [Tech stack](03-TECH-STACK.md) | Every technology, in plain English, with the "why" |
| 04 | [Prerequisites](04-PREREQUISITES.md) | What to install on Windows / Mac / Linux |
| 05 | [Running the project](05-RUNNING-THE-PROJECT.md) | Clone → build → run → verify, step by step |

### Domain 2 — Test

| # | File | What's inside |
|---|---|---|
| 09 | [Testing guide](09-TESTING-GUIDE.md) | Run unit tests + the manual end-to-end smoke test |
| 10 | [Test cases](10-TEST-CASES.md) | 13 named scenarios with exact requests + expected results |
| 11 | [Postman guide](11-POSTMAN-GUIDE.md) | How to import and use the included Postman collection |
| —  | [`postman/OrderHive.postman_collection.json`](postman/OrderHive.postman_collection.json) | The collection itself (13 pre-built, pre-asserted requests) |
| —  | [`postman/OrderHive.postman_environment.json`](postman/OrderHive.postman_environment.json) | The matching environment (service URLs) |

### Domain 3 — Use

| # | File | What's inside |
|---|---|---|
| 06 | [Features](06-FEATURES.md) | The important capabilities, in layman terms |
| 07 | [Use cases](07-USE-CASES.md) | When/where this pattern is actually useful |
| 08 | [API reference](08-API-REFERENCE.md) | Every HTTP endpoint, copy-paste examples, error shapes |
| 12 | [Troubleshooting](12-TROUBLESHOOTING.md) | "If you see X, do Y" |

### Reference

| File | Purpose |
|---|---|
| [Licensing](LICENSING.md) | License of the project + every dependency, with compatibility analysis |
| [`../ARCHITECTURE.md`](../ARCHITECTURE.md) | The deeper architecture write-up (more technical) |
| [`../README.md`](../README.md) | The project's GitHub landing page (short) |

---

## Recommended reading orders

**"I just want to try it on my laptop."**
1. [04 — Prerequisites](04-PREREQUISITES.md)
2. [05 — Running the project](05-RUNNING-THE-PROJECT.md)
3. [10 — Test cases](10-TEST-CASES.md) (do Test 1)

**"I'm evaluating this for a real project."**
1. [01 — What is OrderHive?](01-WHAT-IS-ORDERHIVE.md)
2. [02 — How it works](02-HOW-IT-WORKS.md)
3. [06 — Features](06-FEATURES.md)
4. [07 — Use cases](07-USE-CASES.md)
5. [03 — Tech stack](03-TECH-STACK.md)
6. [`../ARCHITECTURE.md`](../ARCHITECTURE.md)

**"I want to learn distributed-system patterns from this."**
1. [02 — How it works](02-HOW-IT-WORKS.md)
2. [06 — Features](06-FEATURES.md) (sections 2, 3, 4, 5)
3. Read the code in `order-service/src/main/java/com/orderhive/order/service/` (`OrderService`, `OutboxPublisher`)

**"I need to test the system."**
1. [09 — Testing guide](09-TESTING-GUIDE.md)
2. [10 — Test cases](10-TEST-CASES.md)
3. [11 — Postman guide](11-POSTMAN-GUIDE.md)

**"Something's broken."**
1. [12 — Troubleshooting](12-TROUBLESHOOTING.md)
