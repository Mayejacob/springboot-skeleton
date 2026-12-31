# Accounts and sessions

Use Authorization Bearer headers. There are no authentication cookies. CSRF is disabled for this transport. Revisit CSRF before introducing cookies. Serve only behind HTTPS. The registration switch and verification policy are configurable. Keep passwords at least 12 characters and at most 72 UTF-8 bytes. BCrypt cost is 12. Benchmark on your deployment hardware.

The frontend reads the fragment on /verify-email or /reset-password, removes it from browser history and posts the token to the matching API route. Verification lasts 24 hours and reset lasts 15 minutes. Requesting a new link replaces the previous token for that purpose. Forgot-password and resend-verification return generic HTTP 202 responses.

Access tokens use RS256 with issuer, audience and expiry validation. The default lifetime is 480 minutes. The server checks account status, session version and current permissions against PostgreSQL. Suspension, password changes, role assignment and logout-all invalidate access immediately. Logout with a refresh token ends its family. An already issued access token remains usable until expiry or invalidation.

Refresh tokens are opaque and stored as digests. A family expires 30 days after login. Serialize refresh calls on the client and replace both tokens after every success. Replaying a used token revokes its entire family. Use a new login after a lost refresh response.

- USER can read and edit their own profile and change their password.
- ADMIN adds users:read and users:update. Status changes are limited to ordinary users. Pending accounts must first verify.
- SUPER_ADMIN adds roles:manage. Only explicit seeding creates a super administrator. Fixed roles cannot be edited or removed. Custom roles cannot grant roles:manage. Self-assignment and changing a super administrator through the API are blocked.

PATCH /roles/{id} expects both name and the complete permissions set. PUT /users/{id}/roles replaces the entire role list. Authentication and account changes write audit events with a 90-day retention period.
