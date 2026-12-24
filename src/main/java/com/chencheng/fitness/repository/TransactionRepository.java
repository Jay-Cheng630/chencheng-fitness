package com.chencheng.fitness.repository;

import com.chencheng.fitness.model.TransactionRecord;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class TransactionRepository {

    private static final String COLUMNS =
            "id, transaction_number, card_id, card_type_id, card_type_name, card_kind, valid_days, "
                    + "total_uses, standard_price_cents, amount_cents, payment_method, transaction_type, "
                    + "note, transaction_time, request_token";

    private final JdbcTemplate jdbcTemplate;

    public TransactionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<TransactionRecord> findById(long id) {
        List<TransactionRecord> list = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM transactions WHERE id = ?",
                this::mapRow, id);
        return list.stream().findFirst();
    }

    public Optional<TransactionRecord> findByRequestToken(String requestToken) {
        List<TransactionRecord> list = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM transactions WHERE request_token = ?",
                this::mapRow, requestToken);
        return list.stream().findFirst();
    }

    public Optional<TransactionRecord> findByCardId(long cardId) {
        List<TransactionRecord> list = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM transactions WHERE card_id = ?",
                this::mapRow, cardId);
        return list.stream().findFirst();
    }

    public List<TransactionRecord> findByMemberId(long memberId) {
        return jdbcTemplate.query(
                "SELECT t.id, t.transaction_number, t.card_id, t.card_type_id, t.card_type_name, "
                        + "t.card_kind, t.valid_days, t.total_uses, t.standard_price_cents, t.amount_cents, "
                        + "t.payment_method, t.transaction_type, t.note, t.transaction_time, t.request_token "
                        + "FROM transactions t JOIN member_cards c ON c.id = t.card_id "
                        + "WHERE c.member_id = ? ORDER BY t.id DESC",
                this::mapRow, memberId);
    }

    public List<TransactionRecord> findAll() {
        return jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM transactions ORDER BY id DESC",
                this::mapRow);
    }

    public long insert(TransactionRecord record) {
        String sql = "INSERT INTO transactions (transaction_number, card_id, card_type_id, card_type_name, "
                + "card_kind, valid_days, total_uses, standard_price_cents, amount_cents, payment_method, "
                + "transaction_type, note, transaction_time, request_token) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, new String[]{"ID"});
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
            throw new IllegalStateException("未能获取新交易记录的主键");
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
        Object totalUses = rs.getObject("total_uses");
        record.setTotalUses(totalUses == null ? null : ((Number) totalUses).intValue());
        record.setStandardPriceCents(rs.getInt("standard_price_cents"));
        record.setAmountCents(rs.getInt("amount_cents"));
        record.setPaymentMethod(rs.getString("payment_method"));
        record.setTransactionType(rs.getString("transaction_type"));
        record.setNote(rs.getString("note"));
        record.setTransactionTime(rs.getTimestamp("transaction_time").toLocalDateTime());
        record.setRequestToken(rs.getString("request_token"));
        return record;
    }
}