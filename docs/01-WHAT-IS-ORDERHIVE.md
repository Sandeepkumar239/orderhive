# 01 — What is OrderHive?

> One-liner: **OrderHive is a tiny online-shop backend that places an order, charges the customer, reserves stock, ships it, and emails the buyer — and it does all of this safely even when servers crash, networks blip, or the same button gets clicked twice.**

---

## The everyday problem it solves

Imagine you click "Buy now" on an online shop.

A lot has to happen in the background before you see "Order confirmed":

1. The order has to be **saved** in a database.
2. Your card has to be **charged**.
3. The warehouse has to **reserve** the items so nobody else buys the last one.
4. A **shipping label** has to be created.
5. You should get a **confirmation email**.

The problem: these five things live in **five different systems** that talk over the network. The network is unreliable. Servers crash. Code has bugs. People double-click "Buy".

A naive system can easily end up in a bad state — for example:
- Order saved but card not charged → you got something for free.
- Card charged but no shipping → angry customer, refund request.
- Customer clicked "Buy" twice → charged twice for one order.
- Email sent before the order actually saved → ghost order.

OrderHive shows the **patterns used by serious e-commerce / telecom backends** to make sure none of those bad outcomes can happen.

---

## What you can actually do with it today

Right now (Week 1 of the roadmap):

1. **Place an order** by POSTing to a REST API.
2. The order goes into a Postgres database with status `PENDING_PAYMENT`.
3. A few hundred milliseconds later, a (mock) payment is approved.
4. The same order automatically flips to status `PAID`.
5. You can GET the order back any time and check its status.

Behind the scenes, **five tiny services** (order, payment, inventory, shipping, notification) are running and talking to each other through **Kafka** — but you only ever talk to one of them (the order service).

---

## What it's **not**

To be honest:

- It is **not a real payment gateway**. The "payment" is a random number generator that approves or declines.
- It is **not a real shipping integration**. The shipping service today only logs "I would ship this".
- It is **not battle-tested for billions of orders** — it's a teaching/reference project that demonstrates the patterns, not a finished SaaS product.
- It is **not a frontend**. There is no website. You interact with it via HTTP requests (curl, Postman, or any HTTP client).

---

## Who is this project for?

- **Developers** learning how real distributed systems are built (Saga, Outbox, Idempotency, DLQ, …).
- **Architects** evaluating a Spring Boot + Kafka reference stack.
- **Students / job seekers** wanting a real working example of microservices + event-driven architecture for their portfolio.
- **Teams** that want a clean skeleton to fork and extend.

---

## Where to go next

- See how everything fits together → [`02-HOW-IT-WORKS.md`](02-HOW-IT-WORKS.md)
- See the list of technologies and what each one does → [`03-TECH-STACK.md`](03-TECH-STACK.md)
- Want to just run it on your laptop? → [`04-PREREQUISITES.md`](04-PREREQUISITES.md) then [`05-RUNNING-THE-PROJECT.md`](05-RUNNING-THE-PROJECT.md)
