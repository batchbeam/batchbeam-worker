# batchbeam-worker

Async campaign processor for BatchBeam. Resolves recipients from users' Supabase databases, sends emails via Resend, and tracks delivery outcomes.

## Responsibilities

- Picks up `RESOLVING` campaigns on a Postgres `campaign_status` notification, with a 30-second fallback poll
- Fetches recipients from user's Supabase DB via JDBC
- Enforces plan recipient limits and skips suppressed addresses during resolution
- Sends emails through a Postgres outbox via user's Resend API key (BYOK)
- Tracks sent, delivered, bounced, failed counts per recipient
- Times out stuck sends and runs nightly retention cleanup

See [ARCHITECTURE.md](https://github.com/batchbeam/.github/blob/main/ARCHITECTURE.md) for how this service fits into the full system.

## Getting started

See [DEVELOPERS.md](DEVELOPERS.md) for local setup.

## Contributing

See [CONTRIBUTING.md](https://github.com/batchbeam/.github/blob/main/CONTRIBUTING.md).

## License

Copyright (C) 2026 BatchBeam

Licensed under the [GNU Affero General Public License v3.0](LICENSE).
