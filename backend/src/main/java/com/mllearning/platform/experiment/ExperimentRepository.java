package com.mllearning.platform.experiment;

import java.util.List;
import java.util.Optional;
import java.time.Instant;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class ExperimentRepository {

    public record Summary(long id, Instant createdAt, int step, double metricValue) {}

    public record Saved<T>(Summary summary, T snapshot) {}

    private static final RowMapper<Summary> SUMMARY_MAPPER = (row, number) -> new Summary(
            row.getLong("id"), row.getTimestamp("created_at").toInstant(),
            row.getInt("step_count"), row.getDouble("metric_value"));

    private final JdbcClient jdbc;
    private final ObjectMapper json;

    public ExperimentRepository(JdbcClient jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Transactional
    public Summary save(Long id, String algorithm, int step, double metricValue, Object snapshot) {
        var owner = currentUserId();
        if (owner == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if (id != null) {
            int changed = jdbc.sql("""
                    UPDATE experiments SET step_count = :step, metric_value = :metric, snapshot = :snapshot
                    WHERE id = :id AND algorithm = :algorithm AND user_id = :owner AND visibility = 'PRIVATE'
                    """)
                    .param("step", step).param("metric", metricValue).param("snapshot", writeSnapshot(snapshot))
                    .param("id", id).param("algorithm", algorithm).param("owner", owner).update();
            if (changed == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            return summaryById(id, owner);
        }
        var key = new GeneratedKeyHolder();
        jdbc.sql("""
                INSERT INTO experiments (algorithm, step_count, metric_value, snapshot, user_id, visibility)
                VALUES (:algorithm, :step, :metric, :snapshot, :owner, 'PRIVATE')
                """)
                .param("algorithm", algorithm)
                .param("step", step)
                .param("metric", metricValue)
                .param("snapshot", writeSnapshot(snapshot))
                .param("owner", owner)
                .update(key, "id");

        return summaryById(key.getKey().longValue(), owner);
    }

    private Summary summaryById(long id, long owner) {
        return jdbc.sql("SELECT id, created_at, step_count, metric_value FROM experiments WHERE id = :id AND user_id = :owner")
                .param("id", id).param("owner", owner)
                .query(SUMMARY_MAPPER)
                .single();
    }

    public record Page(List<Summary> records, long total) {}

    @Transactional(readOnly = true)
    public Page personalPage(String algorithm, int page) {
        var owner = currentUserId();
        if (owner == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        long count = jdbc.sql("""
                SELECT COUNT(*) FROM experiments WHERE algorithm = :algorithm AND user_id = :owner AND visibility = 'PRIVATE'
                """).param("algorithm", algorithm).param("owner", owner).query(Long.class).single();
        var records = jdbc.sql("""
                SELECT id, created_at, step_count, metric_value FROM experiments
                WHERE algorithm = :algorithm AND user_id = :owner AND visibility = 'PRIVATE'
                ORDER BY id DESC LIMIT 10 OFFSET :offset
                """)
                .param("algorithm", algorithm).param("owner", owner).param("offset", (page - 1L) * 10)
                .query(SUMMARY_MAPPER).list();
        return new Page(records, count);
    }

    public void deletePersonal(String algorithm, long id) {
        var owner = currentUserId();
        if (owner == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        int deleted = jdbc.sql("""
                DELETE FROM experiments
                WHERE id = :id AND algorithm = :algorithm AND user_id = :owner AND visibility = 'PRIVATE'
                """).param("id", id).param("algorithm", algorithm).param("owner", owner).update();
        if (deleted == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private Long currentUserId() {
        String username = AccountSecurity.username();
        if (username == null) return null;
        return jdbc.sql("SELECT id FROM users WHERE username = :username")
                .param("username", username).query(Long.class).single();
    }

    public List<Summary> list(String algorithm, String scope) {
        if (!scope.equals("public") && !scope.equals("mine")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        Long owner = scope.equals("mine") ? currentUserId() : null;
        if (scope.equals("mine") && owner == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return jdbc.sql("""
                SELECT id, created_at, step_count, metric_value FROM experiments
                WHERE algorithm = :algorithm AND visibility = :visibility AND user_id <=> :owner
                ORDER BY id DESC LIMIT 50
                """)
                .param("algorithm", algorithm)
                .param("visibility", scope.equals("mine") ? "PRIVATE" : "PUBLIC")
                .param("owner", owner, java.sql.Types.BIGINT)
                .query(SUMMARY_MAPPER)
                .list();
    }

    public <T> Optional<Saved<T>> find(String algorithm, long id, Class<T> snapshotType) {
        return jdbc.sql("""
                SELECT id, created_at, step_count, metric_value, snapshot FROM experiments
                WHERE id = :id AND algorithm = :algorithm
                  AND (visibility = 'PUBLIC' OR (visibility = 'PRIVATE' AND user_id = :owner))
                """)
                .param("id", id)
                .param("owner", currentUserId(), java.sql.Types.BIGINT)
                .param("algorithm", algorithm)
                .query((row, number) -> new Saved<>(
                        SUMMARY_MAPPER.mapRow(row, number), readSnapshot(row.getString("snapshot"), snapshotType)))
                .optional();
    }

    private String writeSnapshot(Object snapshot) {
        try {
            return json.writeValueAsString(snapshot);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not encode the experiment snapshot", exception);
        }
    }

    private <T> T readSnapshot(String snapshot, Class<T> snapshotType) {
        try {
            return json.readValue(snapshot, snapshotType);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not read the experiment snapshot", exception);
        }
    }
}
