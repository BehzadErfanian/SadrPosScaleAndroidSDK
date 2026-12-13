# SADR HTTP API v1 — 0.1.0-beta.1 preview

Enable Web & HTTP API in Manager; default disabled, default port 8765, loopback only. Start the scale service. Opt in to LAN to bind to private IPv4 addresses on Wi-Fi/Ethernet (and loopback); no internet exposure. Addresses are shown in Manager, URL QR encodes only the address; separate confidential QR dialogs encode the read/control keys as plain text. Network changes are checked every five seconds. If a bind fails, toggle HTTP off/on after resolving the conflict. HTTP is unencrypted: trusted network only, no router port forwarding. No CORS; same-origin Web App included in APK, no CDN. Do not put keys in URL, logs, or screenshots.

Read and control keys are generated locally. Enable controls separately. Control key can read and command only while controls enabled; read key always read-only. Rotate keys to revoke previous connections. Send `Authorization: Bearer <key>` for REST. All three GET routes return the same current snapshot; versioned fields: apiVersion, runtimeVersion, serviceActive, connected (responding link), usbOpen, linkState, status, model, baud, valid, weightGrams, weight (kg), unit, stable, hardwareStable, sampleAgeMs, controlAllowed, capabilities. Null weight means unavailable, not zero. Snapshot freshness at server serialization is 400 ms. Client must expire cached samples and account for network latency. No calibration/serial configuration API.

```http
GET /api/status
GET /api/weight
GET /api/capabilities
POST /api/zero
POST /api/tare
POST /api/clear-tare
POST /api/manual-tare?grams=1350
```

POST has no request body; 202 means queued, not board ACK; 409 rejected, 401 unauthorized, 403 forbidden, 400 invalid input, 503 unavailable/unknown. Do not retry control commands automatically.

WebSocket `ws://<address>:8765/ws`: send the key as the first text frame within 3 s, then receive snapshots every 100 ms. Read-only stream; commands via REST. No token in URL. Max 6 authenticated/in-progress WS sessions, 12 active REST calls, 1 KiB WebSocket frame limit. These limits are not a guarantee against malicious LAN traffic. Browser Web App: open displayed URL, enter either key, choose Persian/English, live weight and capability-gated controls. No key persistence in browser. Display-only delivery tolerance: a server-valid frame may remain visible for up to min(350 ms, 400 ms - sampleAgeMs + 200 ms) after receipt. An explicit invalid frame or disconnect clears immediately. This is not a change to the API/SDK freshness contract, and network transit time is not measured. Commands remain subject to server-side runtime validation; do not use the displayed value as a transaction freshness guarantee. Silent connections expire and reconnect; background tabs discard weight and reconnect on resume. Closing browser does not stop service. HTTP server stops when service stops, restarts with enabled service. SDK/USB remain independent.

Example PowerShell: `Invoke-RestMethod -Uri 'http://192.168.1.186:8765/api/weight' -Headers @{Authorization='Bearer <read-key>'}`. Android native clients should normally use the SDK; HTTPS web apps may be blocked by mixed-content/browser local-network policies when calling plain HTTP. Use the bundled same-origin page or appropriate native client.

Operator confirmed local and mobile Web App live weight, commands, QR pairing and correction of display flicker on the Z100 reference setup.


## One-scan mobile pairing (alpha.9)

In Manager, enable HTTP and opt in to LAN. For the displayed LAN address choose Pair QR — read only or (if controls are enabled) Pair QR — read & control. Scan with the phone's normal camera and open the URL. No browser camera permission, app installation, internet, or copying of the permanent API key is required.

The QR contains `http://<private-address>:8765/#pair=<invitation>`. The fragment is removed with history.replaceState before exchange; it is not an HTTP query or request URL. The browser sends `POST /api/pair` with `Authorization: Bearer <invitation>` and no body. An accepted response contains a separate scoped session bearer token, controlAllowed and expiresInMs. The invitation is never accepted as a REST or WebSocket credential; only the resulting session token is. Session tokens can read the existing public API and open the existing WebSocket, and can send commands only for control sessions when enabled. Neither permanent API key is returned.

- Invitations use 256 bits of SecureRandom entropy, expire after five minutes, and are consumed atomically on first successful exchange. Opening another QR for the same role replaces its unused invitation. Invitations cannot be minted remotely.
- Sessions use independent random credentials, last at most eight hours from redemption, and are held in memory by the current HTTP gateway (maximum 32 paired sessions; existing six concurrent WebSocket limit remains).
- The browser retains the token in the current page's memory only. Wi-Fi reconnect and background/foreground within the same page reuse it. A page reload or closing the page requires a new QR. Explicit Disconnect clears the local token and attempts `POST /api/session/logout` with that token; if offline, server-side revocation is best effort. Unused server sessions expire.
- HTTP listener restart, service stop, key rotation, or a change of HTTP settings/bound addresses invalidates all invitations and paired sessions. Disabling control revokes the old listener generation; no read session can gain control.
- Manual API key entry, separate API key QR dialogs, and address-only QR remain available for developer/integration workflows.

HTTP is plaintext; a network observer can capture credentials, and a person who obtains a valid invitation can redeem it first. Use only trusted LANs, share the QR privately, and rotate keys or stop HTTP if access needs to be revoked. Do not expose this endpoint to the internet. Pairing does not change weighing, SDK, or serial command semantics.

Acceptance: operator reported mobile pairing, live monitoring and subsequent reference-device Beta.1 stability. Detailed expiry/replay/revocation and security matrix results were not supplied.

