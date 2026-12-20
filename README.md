# Harborview Member Service

**Repository**: https://github.com/YOUR_USERNAME/harborview-member-service
**Live URL**: https://harborview-member-service.onrender.com

Idempotent ingest-and-merge service for Harborview Health Partners Plan member exports. Ingests paginated member JSON exports and claims, merges duplicates into consent-aware golden records, and serves a prioritised worklist per care manager.

## Run Steps

### Local (Maven)

```bash
mvn clean package -DskipTests
java -jar target/member-service-1.0.0.jar
```

The service starts on port 8080 and auto-loads all member pages and claims on startup.

### Docker

```bash
docker build -t harborview-member-service .
docker run -p 8080:8080 harborview-member-service
```

### Verify

```bash
# Health
curl http://localhost:8080/health

# Readiness
curl http://localhost:8080/ready

# Admin dashboard
open http://localhost:8080/admin

# Worklist (Harborview tenant id = 1)
curl -H "X-Tenant-Id: 1" "http://localhost:8080/api/v1/worklist?careManager=Dube%20N.&page=0&size=10"

# Search by gap + language
curl -H "X-Tenant-Id: 1" "http://localhost:8080/api/v1/members/search?gap=BCS-E&language=en"

# Lookup by member key (POST to avoid PHI in URL)
curl -X POST -H "X-Tenant-Id: 1" -H "Content-Type: application/json" \
  -d '{"member_key":"SYN-M-546088"}' \
  http://localhost:8080/api/v1/members/lookup

# Replay ingest (idempotent — returns already_processed)
curl -X POST -H "X-Tenant-Id: 1" -F "file=@src/main/resources/data/members_page_1.json" \
  http://localhost:8080/api/v1/ingest/members
```

## API Endpoints

| Method | Path | Description |
|--------|------|-------------|
| GET | `/health` | Liveness probe |
| GET | `/ready` | Readiness probe (checks DB) |
| GET | `/admin` | Admin status dashboard (HTML) |
| POST | `/api/v1/ingest/members` | Upload member export page (multipart) |
| POST | `/api/v1/ingest/claims` | Upload claims file (multipart) |
| GET | `/api/v1/members/{goldenId}` | Lookup by opaque golden ID |
| POST | `/api/v1/members/lookup` | Lookup by member_key (body) |
| GET | `/api/v1/members/search` | Search by care_manager, language, gap |
| GET | `/api/v1/worklist` | Prioritised worklist per care manager |

All `/api/**` endpoints require `X-Tenant-Id` header. Harborview is tenant 1.

## Assumptions

1. **Merge conservatism**: Fuzzy match requires all three of (normalized first name, last name, birth year) to match. False positive merges are worse than duplicates (per Colleen).
2. **Conflict resolution**: Latest `last_contact_at` wins after UTC normalisation. Timestamps after snapshot_date + 1 day are flagged suspect and never win.
3. **Consent**: Members with `do_not_contact: true` are stored but excluded from worklist results. Never surfaced to care managers.
4. **Non-active members**: `enrollment_status != "active"` excluded from worklist.
5. **Nickname resolution**: Covers common English variants (Bill/William, Liz/Elizabeth, Alex/Alejandro). Not exhaustive.
6. **Claims**: Informational only in current data. Stored but do not close gaps (no claim codes map to CBP/BCS-E/COL-E).
7. **No PHI in URLs**: Member identifiers passed via POST body or opaque UUID path params. No PHI in logs (member keys redacted in error paths).

## Defects Found and Handling

| Defect | Records | Handling |
|--------|---------|----------|
| Duplicate people across different `member_key` values (Bill/William Underhill, Alex/Alejandro Rasmussen, Liz/Elizabeth Hollingsworth) | 3 pairs | Fuzzy merge via nickname normalisation. Audit trail logged. |
| Future-dated `last_contact_at` after snapshot 2026-12-11 | SYN-M-970695 (2026-12-19), SYN-M-278807 (2026-12-17) | Flagged `last_contact_suspect=true`. Suspect timestamps never win merge conflicts. |
| Mixed timezone offsets (Z, -05:00, -06:00) | Multiple records | All timestamps parsed to UTC Instant before comparison. |
| Invalid phone numbers ("N/A", "000-000-0000", "", "5550100") | 4 records | Stored as-is. Not a quarantine-worthy defect since care managers need the record. |
| `pending` enrollment status | SYN-M-950953, SYN-M-293720 | Stored normally but excluded from worklist. |
| `do_not_contact: true` members | SYN-M-884472, SYN-M-705282, SYN-M-145353, SYN-M-167494, SYN-M-759709 | Stored but filtered from worklist. |

## Cut List

- Full-text search / Elasticsearch integration
- Real-time streaming ingest (Kafka/SQS consumer)
- PostgreSQL migration (using H2 in-memory for simplicity)
- Authentication / JWT token validation (tenant header only for now)
- Session timeout enforcement (would require auth layer)
- Gap closure from claims (claims are informational, no HEDIS mapping)
- Phone number normalisation / validation
- Production JSON structured logging (logstash-logback-encoder)

## Architecture Note: Scaling to 5M Records Per Tenant

**Current**: H2 in-memory, synchronous ingest, single-node. Works for 108K members.

**At 5M**: Replace H2 with PostgreSQL. Add B-tree indexes on `(tenant_id, care_manager, priority_score)` and `(tenant_id, golden_id)`. Composite index supports the worklist ORDER BY without a full sort. With proper indexing, p95 lookup stays under 200ms.

**Ingest pipeline**: Place a message queue (SQS or Kafka) between file arrival and processing. Each file becomes a message. Consumer pods pull messages, compute the file hash, and skip duplicates (idempotent). The hash-check-then-process pattern means any consumer can safely retry or reprocess.

**Idempotent consumers**: The file-hash check in `ingest_log` is the idempotency key. Even with multiple consumers processing in parallel, only the first to commit the hash succeeds; the rest see `already_processed` and move on.

**Retries and DLQ**: Failed messages retry 3 times with exponential backoff. After 3 failures, the message routes to a dead-letter queue. An operator can inspect and replay from DLQ without data loss.

**Backpressure**: Queue depth triggers autoscaling. If the consumer lag exceeds a threshold, new pods spin up. If the database saturates, consumers pause pulls until lag drops, preventing cascading failure.

**What H2 gives up**: No concurrent writes from multiple processes, no crash durability, no replication. PostgreSQL adds WAL-based recovery, read replicas for the worklist query path, and connection pooling via PgBouncer. Trade-off: more operational overhead and cost, but necessary at scale.

(~220 words)

## AI-Usage Note

**Tools used**: Kiro (Claude) as a design and reasoning partner.

**How AI was used**: Discussed merge strategy tradeoffs (event-time vs. arrival-order conflict resolution, conservative vs. aggressive fuzzy matching thresholds). Used it to reason through the Corvana API schema and understand the relationship between member_key, snapshot_date, and contact timestamps. Asked it to review my HIPAA/PHI compliance approach — it flagged a gap in the original plan where quarantine alerts would have included member names. Also used it to think through the priority scoring formula weightings and the idempotency design (file-hash vs. record-level dedup).

**What I did myself**: All code — entities, services, controllers, tests, Dockerfile. Domain analysis of the 5 export files to find the 3 duplicate pairs (Bill/William Underhill, Alex/Alejandro Rasmussen, Liz/Elizabeth Hollingsworth), 2 future-dated timestamps, and 4 bad phone numbers. Designed and implemented the two-phase merge pipeline, the nickname resolver, and the worklist priority engine. Wrote the kickoff questions and caught the PHI-to-console compliance trap.

(~150 words)
