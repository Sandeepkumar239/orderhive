# 11 — Postman guide

Don't want to type curl? We ship a Postman collection with every important scenario pre-built and pre-asserted.

You'll find these two files in the [`docs/postman/`](postman) folder:

| File | What it is |
|---|---|
| `OrderHive.postman_collection.json` | 13 pre-built requests (happy path, idempotency, validation, 404, all 5 health checks, Prometheus metrics, OpenAPI) — each with built-in tests. |
| `OrderHive.postman_environment.json` | The base URLs for each service on `localhost`. |

---

## Step 1 — Install Postman

If you don't have it: download from <https://www.postman.com/downloads/>.

You can also use the lightweight **Postman web client** (no install needed) at <https://web.postman.co>.

---

## Step 2 — Import the collection and environment

1. Open Postman.
2. Top-left: **Import**.
3. Drag-and-drop **both** files at the same time:
   - `docs/postman/OrderHive.postman_collection.json`
   - `docs/postman/OrderHive.postman_environment.json`
4. Click **Import**.

You should now see:

- A **collection** in the left sidebar called `OrderHive` with 13 requests inside.
- A **environment** in the top-right dropdown called `OrderHive Local`.

**Important:** make sure the top-right environment dropdown is set to **`OrderHive Local`** (not "No environment"), otherwise the `{{orderServiceUrl}}` placeholders won't resolve.

---

## Step 3 — Make sure the stack is running

In a terminal:

```bash
docker compose --profile core --profile app up -d --build
docker compose ps     # confirm all 9 containers are healthy
```

---

## Step 4 — Run the requests

You have two ways to run them.

### Option A — One at a time (recommended the first time)

Click each request in order, hit **Send**, and look at:
- The **Body** tab on the bottom — shows the response.
- The **Test Results** tab — shows the green/red assertions (e.g. "HTTP 201 Created", "status is PENDING_PAYMENT").

After running `1. Place new order — happy path`, the response's `orderId` is **automatically captured** into the collection variable `orderId`. The next request (`2. Wait + Get order`) uses that variable automatically — no copy-paste needed.

### Option B — Run them all in one shot (Collection Runner)

1. Right-click the `OrderHive` collection → **Run collection**.
2. Pick the `OrderHive Local` environment.
3. Click **Run OrderHive**.

You'll see all 13 requests fire in order with a summary like:

```
Iterations 1 / 1
Requests 13 / 13
Test scripts: 30 passed, 0 failed
```

---

## What each request does

| # | Request | What it proves |
|---|---|---|
| 1 | Place new order — happy path | Order is created, returns 201 with PENDING_PAYMENT |
| 2 | Wait + Get order (should be PAID) | The choreography flipped status to PAID within ~2.5s |
| 3 | Idempotency — replay same key | Same request returns same `orderId`, no new DB row |
| 4 | Validation error — empty fields | 400 with clean error envelope |
| 5 | Validation error — negative quantity | 400 mentioning the bad field |
| 6 | 404 — unknown order id | 404 with `code: not_found` |
| 7–11 | Health — all 5 services | All `status: UP` |
| 12 | Prometheus metrics | `orderhive_outbox_published_total` is present |
| 13 | OpenAPI / Swagger spec | The spec JSON is served and contains the orders endpoint |

---

## Tips

- The collection variable **`idempotencyKey`** is regenerated each time you run request #1, so you get a fresh order. To explicitly test the idempotency replay (request #3) on the same key, run #1 then #3 back-to-back **without** touching #1 in between.
- The collection variable **`orderId`** is set by request #1 and read by #2 and #3. If you change the environment, those variables stay in the collection itself (not the env).
- If you point at a remote deployment (Kubernetes, staging, …), duplicate the `OrderHive Local` environment, change the URLs, and select the new env in the dropdown.

---

## Where to go next

- Run the same scenarios from the command line → [`10-TEST-CASES.md`](10-TEST-CASES.md)
- Something not working? → [`12-TROUBLESHOOTING.md`](12-TROUBLESHOOTING.md)
