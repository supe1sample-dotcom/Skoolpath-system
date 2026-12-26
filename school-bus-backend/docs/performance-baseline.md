# Step 20 performance baseline

## Environment and method

Evidence under D:/bus/recovery/step20 includes host.log, db-posture.txt, workload.log, stats.mjs and stats.txt. The Windows laptop reported an i3-4030U, 42% CPU at sampling, 4,122,776 KiB physical RAM and 538,396 KiB available. Drive D used 52,178,874,368 bytes with 23,860,707,328 free. Existing API working set was 10,362,880 bytes and summed PostgreSQL working sets 180,387,840 bytes (shared pages may count more than once). Test DB size was 20,944,563 bytes. No stress or saturation test was attempted.

The optional MEASURE_LOCAL=1 branch in tests/oakridge.test.js runs tests/local-workload.js on the guarded synthetic database. One bus with two SSE streams increased to two buses with four streams, five rounds per stage. Each bus used its assigned conductor. The dataset contains 30 buses and 1,200 students. The dashboard read was the buses list. The test used 10 marks with notification processing, 15 four-fix batches, live GPS and heartbeat, four concurrent reads and the ETA worker scan. Setup, login and stream establishment are outside HTTP percentiles. No further ramp on this 4 GB machine.

## Results

Times in ms. Median averages the two middle values for even counts. p95 uses nearest rank.

| Operation | n | Median | p95 | Max |
|---|---:|---:|---:|---:|
| All HTTP | 95 | 26.86 | 116.68 | 378.80 |
| GPS | 15 | 46.28 | 116.68 | 116.68 |
| Heartbeat | 15 | 15.87 | 22.75 | 22.75 |
| Sync | 15 | 65.48 | 87.75 | 87.75 |
| Attendance | 10 | 20.73 | 30.04 | 30.04 |
| Buses | 10 | 22.07 | 207.41 | 207.41 |
| Fleet | 10 | 26.14 | 243.59 | 243.59 |
| Notifications | 10 | 23.96 | 250.46 | 250.46 |
| Child status | 10 | 28.54 | 378.80 | 378.80 |
| ETA refresh scan | 10 | 26.06 | 32.95 | 32.95 |

No HTTP errors or sync item failures. 60 fixes divided by summed batch durations gave 58.38 events/s. This is service time throughput. Across 2.52 seconds of mixed traffic Node used 39.7% of one core including the test driver. RSS ranged from 131,239,936 to 143,794,176 bytes. Minimum free memory was 560,889,856 bytes. Sampled pool occupancy was 1–5 connections (configured maximum 5) and no queued callers. Streams stayed connected through both stages. Longer reconnect and withdrawal tests run separately. ETA times include candidate discovery and can include no-op scans. GPS and heartbeat timings include inline ETA handling.

## Resource and plan review

Nine scoped EXPLAIN ANALYZE BUFFERS probes took 0.060–0.353 ms execution time, including latest live state, ongoing trips, attendance, parent links, school students, GPS history, trip ETA, notifications and duplicate lookup. The tiny live table used a sequential scan. No new index is justified at this size. History grew by 75 rows and 10,800 bytes of tuple data, excluding index, WAL and page overhead. Retain history. Monitor storage and launcher logs before extended operation. No automatic log rotation was verified.

Transactions release in finally. Idle failures are handled. SSE caps at four per session and 64 overall, limits output to 512 KiB and clears polling timers on close. ETA runs serially in pages of 32 with a busy guard and skip-locked trip rows. Standard paging caps at 200, inbox at 100, sync at 100 and JSON at 1 MiB. Snapshot payloads scale with enrollment. Conductor retries back off to 64 seconds and keep unresolved events. Results establish only this short workload.
