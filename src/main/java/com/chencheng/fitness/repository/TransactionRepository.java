package com.chencheng.fitness.repository;

import com.chencheng.fitness.model.TransactionRecord;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class TransactionRepository {

    private static final String SELECT_JOIN =
            "SELECT t.id, t.transaction_number, t.card_id, t.card_type_id, t.card_type_name, "
                    + "t.card_kind, t.valid_days, t.total_uses, t.standard_price_cents, t.amount_cents, "
                    + "t.payment_method, t.transaction_type, t.note, t.transaction_time, t.request_token, "
                    + "m.id AS member_id, m.member_number, m.name AS member_name, m.phone AS member_phone, "
                    + "c.card_number "
                    + "FROM transactions t "
                    + "JOIN member_cards c ON t.card_id = c.id "
                    + "JOIN members m ON c.member_id = m.id ";

    private final JdbcTemplate jdbcTemplate;

    public TransactionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<TransactionRecord> findById(long id) {
        return jdbcTemplate.query(SELECT_JOIN + "WHERE t.id = ?", this::mapRow, id)
                .stream().findFirst();
    }

    public Optional<TransactionRecord> findByRequestToken(String requestToken) {
        return jdbcTemplate.query(SELECT_JOIN + "WHERE t.request_token = ?", this::mapRow, requestToken)
                .stream().findFirst();
    }

    public List<TransactionRecord> findByCardId(long cardId) {
        return jdbcTemplate.query(SELECT_JOIN + "WHERE t.card_id = ? ORDER BY t.transaction_time DESC, t.id DESC",
                this::mapRow, cardId);
    }

    public List<TransactionRecord> findByMemberId(long memberId) {
        return jdbcTemplate.query(
                SELECT_JOIN + "WHERE c.member_id = ? ORDER BY t.transaction_time DESC, t.id DESC",
                this::mapRow, memberId);
    }

    public List<TransactionRecord> findAll() {
        return jdbcTemplate.query(
                SELECT_JOIN + "ORDER BY t.transaction_time DESC, t.id DESC",
                this::mapRow);
    }

    public List<TransactionRecord> searchPage(String keyword, String transactionType, int limit, int offset) {
        StringBuilder sql = new StringBuilder(SELECT_JOIN);
        List<Object> params = new ArrayList<>();
        appendWhere(sql, params, keyword, transactionType);
        sql.append("ORDER BY t.transaction_time DESC, t.id DESC LIMIT ? OFFSET ?");
        params.add(limit);
        params.add(offset);
        return jdbcTemplate.query(sql.toString(), this::mapRow, params.toArray());
    }

    public int count(String keyword, String transactionType) {
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) FROM transactions t "
                        + "JOIN member_cards c ON t.card_id = c.id "
                        + "JOIN members m ON c.member_id = m.id");
        List<Object> params = new ArrayList<>();
        appendWhere(sql, params, keyword, transactionType);
        Integer count = jdbcTemplate.queryForObject(sql.toString(), Integer.class, params.toArray());
        return count == null ? 0 : count;
    }

    public long sumAmountCents(String transactionType) {
        StringBuilder sql = new StringBuilder("SELECT COALESCE(SUM(t.amount_cents), 0) FROM transactions t");
        List<Object> params = new ArrayList<>();
        if (transactionType != null && !transactionType.isBlank()) {
            sql.append(" WHERE t.transaction_type = ?");
            params.add(transactionType.trim());
        }
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, params.toArray());
        return total == null ? 0L : total;
    }

    /**
     * 统计指定时间段内登记的实收金额，开始时间包含、结束时间不包含。
     */
    public long sumAmountCentsBetween(java.time.LocalDateTime startTime, java.time.LocalDateTime endTime) {
        Long total = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(amount_cents), 0) FROM transactions "
                        + "WHERE transaction_time >= ? AND transaction_time < ?",
                Long.class, Timestamp.valueOf(startTime), Timestamp.valueOf(endTime));
        return total == null ? 0L : total;
    }

    private void appendWhere(StringBuilder sql, List<Object> params, String keyword, String transactionType) {
        sql.append(" WHERE 1 = 1");
        if (keyword != null && !keyword.isBlank()) {
            String like = "%" + keyword.trim().toLowerCase() + "%";
            sql.append(" AND (LOWER(m.name) LIKE ? OR LOWER(m.phone) LIKE ? "
                    + "OR LOWER(m.member_number) LIKE ? OR LOWER(c.card_number) LIKE ? "
                    + "OR LOWER(t.transaction_number) LIKE ? OR LOWER(t.card_type_name) LIKE ?)");
            for (int i = 0; i < 6; i++) {
                params.add(like);
            }
        }
        if (transactionType != null && !transactionType.isBlank()) {
            sql.append(" AND t.transaction_type = ?");
            params.add(transactionType.trim());
        }
    }

    public long insert(TransactionRecord record) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO transactions (transaction_number, card_id, card_type_id, card_type_name, card_kind, "
                            + "valid_days, total_uses, standard_price_cents, amount_cents, payment_method, "
                            + "transaction_type, note, transaction_time, request_token) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    new String[]{"ID"});
            ps.setString(1, record.getTransactionNumber());
            ps.setLong(2, record.getCardId());
            ps.setLong(3, record.getCardTypeId());
            ps.setString(4, record.getCardTypeName());
            ps.setString(5, record.getCardKind());
            ps.setInt(6, record.getValidDays());
            if (record.getTotalUses() == null) {
                ps.setNull(7, java.sql.Types.INTEGER);
            } else {
                ps.setInt(7, record.getTotalUses());
            }
            ps.setInt(8, record.getStandardPriceCents());
            ps.setInt(9, record.getAmountCents());
            ps.setString(10, record.getPaymentMethod());
            ps.setString(11, record.getTransactionType());
            ps.setString(12, record.getNote());
            ps.setTimestamp(13, Timestamp.valueOf(record.getTransactionTime()));
            ps.setString(14, record.getRequestToken());
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("没有取得交易记录主键");
        }
        return key.longValue();
    }

    private TransactionRecord mapRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        TransactionRecord record = new TransactionRecord();
        record.setId(rs.getLong("id"));
        record.setTransactionNumber(rs.getString("transaction_number"));
        record.setCardId(rs.getLong("card_id"));
        record.setCardTypeId(rs.getLong("card_type_id"));
        record.setCardTypeName(rs.getString("card_type_name"));
        record.setCardKind(rs.getString("card_kind"));
        record.setValidDays(rs.getInt("valid_days"));
        int totalUses = rs.getInt("total_uses");
        record.setTotalUses(rs.wasNull() ? null : totalUses);
        record.setStandardPriceCents(rs.getInt("standard_price_cents"));
        record.setAmountCents(rs.getInt("amount_cents"));
        record.setPaymentMethod(rs.getString("payment_method"));
        record.setTransactionType(rs.getString("transaction_type"));
        record.setNote(rs.getString("note"));
        Timestamp time = rs.getTimestamp("transaction_time");
        record.setTransactionTime(time == null ? null : time.toLocalDateTime());
        record.setRequestToken(rs.getString("request_token"));
        record.setMemberId(rs.getLong("member_id"));
        record.setMemberNumber(rs.getString("member_number"));
        record.setMemberName(rs.getString("member_name"));
        record.setMemberPhone(rs.getString("member_phone"));
        record.setCardNumber(rs.getString("card_number"));
        return record;
    }
}