# API Probe Android

This version adds repeated latency measurement for API testing.

## New benchmark features
- Run 1 to 5000 repeated requests
- Keep every per-request latency sample
- View min, max, average, p50, p95, and p99
- See the first 30 samples directly in the app
- CSV text generated in-app for copy/export

## Example use case
- Set method to GET or POST
- Enter URL
- Set `Benchmark request count` to 500
- Tap `Run benchmark`
- Open the Benchmark tab to inspect all results

## Notes
- Requests currently run sequentially for clean latency sampling
- A delay between requests can be configured in milliseconds
- For very large result sets, exporting to a file is the next feature to add
