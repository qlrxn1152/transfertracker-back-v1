# Refresh Token session / deployment

## Contract

- Access Token: existing JWT, 3,600 seconds. Refreshed JWT expires no later than the session.
- Refresh Token: opaque random 256-bit secret + session UUID, SHA-256 digest stored; one session per browser login.
- Absolute expiry: 7 days from issue, UTC. Rotation never extends it.
- Reuse of a previously consumed credential revokes its session and is committed before the 401 response.
- A random incorrect secret must not revoke a legitimate session.
- Pessimistic write lock is held only during DB state transition. The Kakao network call happens before session creation.
- Logout revokes refresh session; already-issued stateless access JWTs remain valid until expiry.
- Daily cleanup removes sessions seven days after expiry, with cascade deletion of consumed token hashes.

## HTTP

| Request | Browser requirements | Response |
|---|---|---|
| POST /api/members/login | JSON credentials, Origin + X-Veyro-Auth: 1 for cookie flow | existing member DTO + HttpOnly cookie |
| POST /api/auth/refresh | cookie, exact allowed Origin, X-Veyro-Auth: 1; no Authorization header | member DTO + rotated cookie; 401 clears invalid cookie |
| POST /api/auth/logout | cookie, exact allowed Origin, X-Veyro-Auth: 1 | 204 + cleared cookie |
| GET /api/auth/kakao/authorize?web=true | frontend same-origin proxy | state cookie + Kakao redirect |
| GET /api/auth/kakao/callback | validated state cookie | new refresh cookie and frontend callback without JWT in URL |

Cookie is host-only, HttpOnly, SameSite=Lax, Path=/api, Secure in prod. Auth responses use no-store. Existing bearer-only login requests without the custom header keep their response contract. Private /api/members/** routes require authenticated JWT except signup/login. No blanket credentialed wildcard CORS.

## Rollout

1. Run backend compile/test locally with Docker available; confirm Flyway V31 against MySQL. Do not edit V1–V30.
2. Register the additional exact redirect URI at Kakao Developers (do not delete legacy URI).
3. Configure Railway (example host; replace with the actual canonical Vercel origin, no trailing slash):
   - FRONTEND_URL=https://your-project.vercel.app
   - AUTH_ALLOWED_ORIGINS=https://your-project.vercel.app
   - CORS_ALLOWED_ORIGIN_PATTERNS must also include the exact frontend origin; preserve other required existing origins.
   - KAKAO_WEB_REDIRECT_URI=https://your-project.vercel.app/api/auth/kakao/callback
   - Keep existing KAKAO_REDIRECT_URI.
   - Ensure prod profile is active. Keep jwt.access-token-expiration-seconds=3600.
4. Deploy backend before new web frontend. New web auth routes use Vercel same-origin external rewrites.
5. Verify browser Network and Application tabs: login sets host-only cookie on frontend, no credentials in localStorage, refresh rotates cookie, access JWT exp-iat <= 3600, fixed refresh expiry, reload restores login, 401 is retried once, logout clears cookie and DB session.
6. Test actual Kakao authorize/callback (state cookie and multiple Set-Cookie headers through proxy) and Safari/mobile; proxy behavior cannot be proven by backend-only tests.

## Limitations

Old access-only sessions require one re-login. Legacy Kakao callback and Apps in Toss bearer-only clients do not gain 7-day sessions until migrated to a compatible first-party auth origin. Modern web tabs serialize refresh via Web Locks; old browser fallback serializes only within one tab and replay may force re-login. A response lost after rotation can also force re-login; no unsafe grace window. Already-issued JWTs are not instantly revoked by refresh-session logout. Rate limiting and a user-facing device management screen are follow-ups.

No production settings, DB or deployment changed by this PR.
