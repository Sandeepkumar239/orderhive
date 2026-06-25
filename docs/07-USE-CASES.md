# 07 — Use cases (when is this kind of system useful?)

OrderHive isn't trying to *be* a real e-commerce platform — it's a working reference. But the **patterns** it implements show up in nearly every serious distributed backend. Here are the situations where this design pays for itself.

---

## 1. Online retail order processing (the obvious one)

Any e-commerce flow — Amazon-style marketplace, Shopify-style store, a niche online shop — needs to coordinate **order → payment → inventory → shipping → notification** without losing data or double-charging customers. This is literally what OrderHive demonstrates.

> Real-world example: a small Shopify-clone where the catalogue, checkout, and warehouse are independently deployed.

---

## 2. Telecom order management

When you sign up for a new mobile plan, behind the scenes:

- A subscription is provisioned.
- Your SIM is shipped.
- Billing is set up.
- Number portability is requested with the old carrier.
- An activation SMS is sent.

These are five different systems run by five different teams. They communicate via events on a Kafka backbone exactly like OrderHive.

---

## 3. Food delivery / ride-sharing dispatch

When you tap "Place order" on Uber Eats or Swiggy:

- The order is created.
- Payment is authorised on your card.
- The restaurant accepts.
- A rider is assigned.
- Real-time tracking is set up.
- Push notifications fire as the order progresses.

Identical event-choreography shape. The "Saga" pattern is critical: if the restaurant rejects, the card auth needs to be reversed — that's a compensating event, which is what `OutOfStock` and `PaymentFailed` model in OrderHive.

---

## 4. Banking / fintech transfers

A "send money to friend" tap kicks off:

1. Debit your account.
2. Push to the rails (UPI, ACH, SEPA).
3. Credit the recipient.
4. Send both parties a notification.

Each of these can fail. Each retry must be **idempotent** so a network blip doesn't trigger double debits. The `Idempotency-Key + processed_event ledger` pattern is straight out of how Stripe, Plaid, and major banking APIs work.

---

## 5. Insurance claim processing

You file a claim:

- Claim intake validates the policy.
- Fraud detection scores it.
- An adjuster is assigned.
- Documents are requested from third parties.
- A payout is approved and dispatched.
- The customer is notified at every step.

Each step is owned by a different team and runs at its own pace. Events on a topic decouple them perfectly.

---

## 6. Onboarding / KYC workflows

A new bank-account or SaaS-signup flow:

1. Capture the form.
2. Run identity verification with a 3rd-party.
3. Run sanctions/PEP screening.
4. Create the account.
5. Provision starter resources.
6. Send a welcome email.

Step 2 and 3 are external API calls that can be slow or down. The transactional outbox guarantees the original signup is never lost while the slow steps run in the background.

---

## 7. IoT / event ingestion pipelines

A field of smart meters or sensors fires millions of readings per minute. They land in Kafka, where:

- Real-time analytics consume them.
- A storage service writes them to a data lake.
- An alerting service watches for thresholds.

Same shape: one event, many independent consumers, each idempotent.

---

## 8. Workflow / approval engines

HR onboarding, expense approvals, document workflows — anywhere a multi-step process spans multiple teams or systems and each step can be retried or rolled back.

---

## When you should **NOT** use this pattern

Honest list — event-driven microservices are not a free lunch.

| Don't use it when... | Reason |
|---|---|
| Your whole app fits in one team and one database. | The overhead (Kafka, multiple services, multiple deployments) buys you nothing. |
| You need strict serializable consistency across "modules". | Eventually-consistent choreography is the wrong tool — use a monolith with one transaction. |
| Your traffic is < 10 requests/day. | Operational complexity vastly outweighs the benefit. |
| You can't afford SRE/operational overhead. | Kafka in prod, observability, schema registry — these all need people. |

A modular monolith is often a better starting point. OrderHive is what you migrate to **once you have the scale problem that justifies it.**

---

## Why use OrderHive as a starting point (not from scratch)?

Because the boring stuff is already done correctly:

- The transactional outbox is wired up.
- Idempotency on both producer and consumer sides is wired up.
- Topics are provisioned safely (no 1-partition surprises).
- Each service has health, metrics, validation, and a clean error envelope.
- CI builds + scans + publishes images.
- Docker Compose lets a new dev be productive in 5 minutes.

You spend your time on **your** business logic, not on re-discovering every pitfall.

---

## Where to go next

- Features inventory → [`06-FEATURES.md`](06-FEATURES.md)
- HTTP API → [`08-API-REFERENCE.md`](08-API-REFERENCE.md)
