# Bakong Open API Cambodia Proxy Relay Setup Guide (Nginx + Certbot HTTPS)

## 1. Why a Cambodia Relay Is Needed

The National Bank of Cambodia's official **Bakong Open API** (`https://api-bakong.nbc.gov.kh`) enforces strict regional IP geo-blocking:

- **Allowed:** IP addresses physically located inside **Cambodia** (local ISPs or Cambodia-hosted VMs).
- **Blocked:** Overseas cloud servers (GCP Singapore `asia-southeast1`, AWS, DigitalOcean, Vercel, etc.) typically receive `403 Forbidden` or connection timeouts.

Because `a8s-billing-service` (`BakongKhqrPaymentAdapter.java`) already generates valid EMVCo / NBC KHQR strings locally, your Cambodia VM only needs a lightweight **Nginx reverse proxy** to forward transaction verification calls (`/v1/check_transaction_by_md5`) to NBC.

```mermaid
flowchart LR
    A["a8s-billing-service<br/>(GCP / Overseas Cloud)"] -->|"HTTPS POST /v1/check_transaction_by_md5<br/>Authorization: Bearer NBC_JWT<br/>X-Relay-Key: SECRET"| B["Cambodia VM (103.78.129.156)<br/>https://bakong-relay.seang.shop<br/>Nginx + Certbot TLS"]
    B -->|"HTTPS (Cambodia IP)"| C["Official NBC Bakong Open API<br/>https://api-bakong.nbc.gov.kh"]
```

### Comparison with Legacy Proxy (`payment.anajak-khmer.site`)

| Aspect | Legacy `payment.anajak-khmer.site` | Your Relay `bakong-relay.seang.shop` |
|---|---|---|
| **Status** | Offline / Expired (`NXDOMAIN`) | Owned & controlled by you (`seang.shop`) |
| **KHQR Generation** | Handled by external backend app | Handled locally inside `a8s-billing-service` |
| **Runtime on VM** | Full backend application | ~20 lines of Nginx config (zero code) |
| **Security** | Third-party controlled | Protected by HTTPS + `X-Relay-Key` + your NBC JWT |

---

## 2. Step-by-Step Setup on Cambodia VM (`103.78.129.156`)

### Step 1: Configure Cloudflare DNS

In Cloudflare DNS for `seang.shop`, create an `A` record:

- **Type:** `A`
- **Name:** `bakong-relay`
- **IPv4 address:** `103.78.129.156`
- **Proxy status:** **DNS Only (Grey Cloud)**
  - Keep Grey Cloud enabled so Let's Encrypt (`certbot`) can reach your VM directly on port `80` for HTTP-01 domain validation and automatic certificate renewal.

---

### Step 2: Install Nginx + Certbot and Open Firewall Ports

SSH into your Cambodia VM (`103.78.129.156`) and run:

```bash
sudo apt update
sudo apt install -y nginx certbot python3-certbot-nginx

# Open ports 80 and 443 if UFW is enabled
sudo ufw allow 'Nginx Full'
sudo ufw status
```

> **Note:** Also confirm ports `80` (HTTP) and `443` (HTTPS) are open in your VM provider's firewall / security group.

---

### Step 3: Create the Nginx Reverse Proxy Config

Create the Nginx site configuration:

```bash
sudo nano /etc/nginx/sites-available/bakong-relay
```

Paste the following configuration and replace `YOUR_STRONG_RELAY_SECRET` with a strong random secret (e.g., generated via `openssl rand -hex 32`):

```nginx
server {
    listen 80;
    server_name bakong-relay.seang.shop;

    # Expose ONLY Bakong transaction verification endpoints (never an open proxy)
    location ~ ^/v1/(check_transaction_by_md5|check_transaction_by_hash|check_transaction_by_short_hash)$ {
        # Block unauthorized callers from abusing your Cambodia IP
        if ($http_x_relay_key != "YOUR_STRONG_RELAY_SECRET") {
            return 403 '{"error":"Forbidden"}';
        }

        proxy_pass https://api-bakong.nbc.gov.kh;
        proxy_ssl_server_name on;
        proxy_set_header Host api-bakong.nbc.gov.kh;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For "";
        proxy_set_header Authorization $http_authorization;
        proxy_set_header Content-Type "application/json";

        proxy_connect_timeout 10s;
        proxy_read_timeout 15s;
    }

    location /health {
        add_header Content-Type application/json;
        return 200 '{"status":"ok"}';
    }

    location / {
        return 404;
    }
}
```

Enable the site, validate syntax, and reload Nginx:

```bash
sudo ln -sf /etc/nginx/sites-available/bakong-relay /etc/nginx/sites-enabled/bakong-relay
sudo nginx -t
sudo systemctl reload nginx
```

---

### Step 4: Issue Free HTTPS Certificate with Certbot

Run Certbot to obtain a free Let's Encrypt TLS certificate and automatically configure port `443` + HTTP→HTTPS redirection:

```bash
sudo certbot --nginx -d bakong-relay.seang.shop
```

When prompted:
1. Enter your email address for renewal notices.
2. Agree to the Terms of Service (`Y`).
3. Choose **Redirect** so all `http://` requests redirect to `https://`.

Verify that automatic certificate renewal works:

```bash
sudo certbot renew --dry-run
```

---

### Step 5: Verify & Test the HTTPS Relay

#### 1. Verify Cambodia VM IP works directly against NBC (run on the VM)
```bash
curl -X POST https://api-bakong.nbc.gov.kh/v1/check_transaction_by_md5 \
  -H "Authorization: Bearer YOUR_NBC_JWT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"md5":"00000000000000000000000000000000"}'
```
Expected response from NBC:
```json
{"responseCode":1,"errorCode":1,"responseMessage":"Transaction could not be found.","data":null}
```

#### 2. Health check from any machine (PC or GCP)
```bash
curl https://bakong-relay.seang.shop/health
```
Expected response:
```json
{"status":"ok"}
```

#### 3. Security check without `X-Relay-Key` (must be rejected)
```bash
curl -i -X POST https://bakong-relay.seang.shop/v1/check_transaction_by_md5 \
  -H "Content-Type: application/json" \
  -d '{"md5":"00000000000000000000000000000000"}'
```
Expected response:
```text
HTTP/2 403
{"error":"Forbidden"}
```

#### 4. Full end-to-end relay check through HTTPS
```bash
curl -X POST https://bakong-relay.seang.shop/v1/check_transaction_by_md5 \
  -H "X-Relay-Key: YOUR_STRONG_RELAY_SECRET" \
  -H "Authorization: Bearer YOUR_NBC_JWT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"md5":"00000000000000000000000000000000"}'
```
Expected response from NBC through your relay:
```json
{"responseCode":1,"errorCode":1,"responseMessage":"Transaction could not be found.","data":null}
```

---

## 3. Connecting `a8s-billing-service`

In `config-repo/billing-service/billing-service.yml`, configure the environment variables for `a8s-billing-service`:

```yaml
bakong:
  account-id: ${BAKONG_ACCOUNT_ID:sim_pengseang@aclb}
  gateway-url: ${BAKONG_GATEWAY_URL:https://bakong-relay.seang.shop}
  gateway-secret: ${BAKONG_GATEWAY_SECRET:}       # Your official NBC Bakong JWT token
  relay-key: ${BAKONG_RELAY_KEY:}                 # Matches YOUR_STRONG_RELAY_SECRET in Nginx
  nbc-api-mode: ${BAKONG_NBC_API_MODE:true}       # Uses local EMVCo KHQR + /v1/check_transaction_by_md5
  test-mode: ${BAKONG_TEST_MODE:true}             # true = $0.01 test payments; false = full price
  mock-mode: ${BAKONG_MOCK_MODE:false}            # false = live Bakong verification
```

> **Implementation Note:** Ensure `BakongKhqrPaymentAdapter.java` checks `properties.isNbcApiMode() || gatewayUrl.contains("nbc.gov.kh")` and attaches the `X-Relay-Key` header when `bakong.relay-key` is configured.

---

## 4. Troubleshooting

| Symptom | Likely Cause | Fix |
|---|---|---|
| `certbot` fails with timeout on port 80 | Cloudflare Proxy (Orange Cloud) is ON or port 80 is closed | Switch DNS to **Grey Cloud (DNS Only)** and open port `80` in VM firewall |
| Relay returns `403 {"error":"Forbidden"}` | Missing or mismatched `X-Relay-Key` header | Verify `BAKONG_RELAY_KEY` matches Nginx `$http_x_relay_key` |
| Relay returns `502 Bad Gateway` | Nginx missing SNI to NBC | Ensure `proxy_ssl_server_name on;` and `proxy_set_header Host api-bakong.nbc.gov.kh;` are set |
| NBC returns `403` even from the VM | VM IP is not geolocated in Cambodia | Confirm with `curl https://ipinfo.io/country` on the VM (must return `KH`) |
