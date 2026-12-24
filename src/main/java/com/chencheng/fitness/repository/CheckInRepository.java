package com.chencheng.fitness.repository;

import com.chencheng.fitness.model.CheckIn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class CheckInRepository {

    private static final String COLUMNS =
            "id, card_id, member_id, check_in_time, check_in_date, day_key, remaining_uses_after, request_token";

    private static final String SELECT_JOIN =
            "SELECT ci.id, ci.card_id, ci.member_id, ci.check_in_time, ci.check_in_date, ci.day_key, "
                    + "ci.remaining_uses_after, ci.request_token, "
                    + "m.name AS member_name, m.member_number, m.phone AS member_phone, "
                    + "c.card_number, c.card_type_name, c.card_kind "
                    + "FROM check_ins ci "
                    + "JOIN members m ON ci.member_id = m.id "
                    + "JOIN member_cards c ON ci.card_id = c.id ";

    private final JdbcTemplate jdbcTemplate;

    public CheckInRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<CheckIn> findById(long id) {
        List<CheckIn> list = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM check_ins WHERE id = ?",
                this::mapRow, id);
        return list.stream().findFirst();
    }

    public Optional<CheckIn> findByRequestToken(String requestToken) {
        List<CheckIn> list = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM check_ins WHERE request_token = ?",
                this::mapRow, requestToken);
        return list.stream().findFirst();
    }

    public Optional<CheckIn> findByDayKey(String dayKey) {
        List<CheckIn> list = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM check_ins WHERE day_key = ?",
                this::mapRow, dayKey);
        return list.stream().findFirst();
    }

    public Optional<CheckIn> findByMemberIdAndDate(long memberId, LocalDate checkInDate) {
        List<CheckIn> list = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM check_ins WHERE member_id = ? AND check_in_date = ? "
                        + "ORDER BY id DESC FETCH FIRST 1 ROWS ONLY",
                this::mapRow, memberId, Date.valueOf(checkInDate));
        return list.stream().findFirst();
    }

    public List<CheckIn> findByCardId(long cardId) {
        return jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM check_ins WHERE card_id = ? ORDER BY id DESC",
                this::mapRow, cardId);
    }

    public List<CheckIn> findByMemberId(long memberId) {
        return jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM check_ins WHERE member_id = ? ORDER BY id DESC",
                this::mapRow, memberId);
    }

    public List<CheckIn> findAll() {
        return jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM check_ins ORDER BY id DESC",
                this::mapRow);
    }

    public int countDistinctMembersByDate(LocalDate date) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(DISTINCT member_id) FROM check_ins WHERE check_in_date = ?",
                Integer.class, Date.valueOf(date));
        return count == null ? 0 : count;
    }

    public List<CheckIn> findRecent(int limit) {
        return jdbcTemplate.query(
                SELECT_JOIN + "ORDER BY ci.check_in_time DESC, ci.id DESC LIMIT ?",
                this::mapJoinRow, limit);
    }

    public List<CheckIn> searchPage(String keyword, LocalDate date, int limit, int offset) {
        StringBuilder sql = new StringBuilder(SELECT_JOIN);
        List<Object> params = new ArrayList<>();
        appendWhere(sql, params, keyword, date);
        sql.append("ORDER BY ci.check_in_time DESC, ci.id DESC LIMIT ? OFFSET ?");
        params.add(limit);
        params.add(offset);
        return jdbcTemplate.query(sql.toString(), this::mapJoinRow, params.toArray());
    }

    public int count(String keyword, LocalDate date) {
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) FROM check_ins ci "
                        + "JOIN members m ON ci.member_id = m.id "
                        + "JOIN member_cards c ON ci.card_id = c.id");
        List<Object> params = new ArrayList<>();
        appendWhere(sql, params, keyword, date);
        Integer count = jdbcTemplate.queryForObject(sql.toString(), Integer.class, params.toArray());
        return count == null ? 0 : count;
    }

    private void appendWhere(StringBuilder sql, List<Object> params, String keyword, LocalDate date) {
        sql.append(" WHERE 1 = 1");
        if (keyword != null && !keyword.isBlank()) {
            String like = "%" + keyword.trim().toLowerCase() + "%";
            sql.append(" AND (LOWER(m.name) LIKE ? OR LOWER(m.phone) LIKE ? "
                    + "OR LOWER(m.member_number) LIKE ? OR LOWER(c.card_number) LIKE ? "
                    + "OR LOWER(c.card_type_name) LIKE ?)");
            for (int i = 0; i < 5; i++) {
                params.add(like);
            }
        }
        if (date != null) {
            sql.append(" AND ci.check_in_date = ?");
            params.add(Date.valueOf(date));
        }
    }

    public Optional<CheckIn> findLatestByCardId(long cardId) {
        List<CheckIn> list = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM check_ins WHERE card_id = ? ORDER BY id DESC FETCH FIRST 1 ROWS ONLY",
                this::mapRow, cardId);
        return list.stream().findFirst();
    }

    public long insert(CheckIn checkIn) {
        String sql = "INSERT INTO check_ins (card_id, member_id, check_in_time, check_in_date, "
                + "day_key, remaining_uses_after, request_token) VALUES (?, ?, ?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, new String[]{"ID"});
            ps.setLong(1, checkIn.getCardId());
            ps.setLong(2, checkIn.getMemberId());
            ps.setTimestamp(3, Timestamp.valueOf(checkIn.getCheckInTime()));
            ps.setDate(4, Date.valueOf(checkIn.getCheckInDate()));
            if (checkIn.getDayKey() == null) {
                ps.setNull(5, java.sql.Types.VARCHAR);
            } else {
                ps.setString(5, checkIn.getDayKey());
            }
            if (checkIn.getRemainingUsesAfter() == null) {
                ps.setNull(6, java.sql.Types.INTEGER);
            } else {
                ps.setInt(6, checkIn.getRemainingUsesAfter());
            }
            ps.setString(7, checkIn.getRequestToken());
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("未能获取新打卡记录的主键");
        }
        return key.longValue();
    }

    private CheckIn mapRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        CheckIn checkIn = new CheckIn();
        checkIn.setId(rs.getLong("id"));
        checkIn.setCardId(rs.getLong("card_id"));
        checkIn.setMemberId(rs.getLong("member_id"));
        checkIn.setCheckInTime(rs.getTimestamp("check_in_time").toLocalDateTime());
        checkIn.setCheckInDate(rs.getObject("check_in_date", LocalDate.class));
        checkIn.setDayKey(rs.getString("day_key"));
        Object remaining = rs.getObject("remaining_uses_after");
        checkIn.setRemainingUsesAfter(remaining == null ? null : ((Number) remaining).intValue());
        checkIn.setRequestToken(rs.getString("request_token"));
        return checkIn;
    }

    private CheckIn mapJoinRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        CheckIn checkIn = mapRow(rs, rowNum);
        checkIn.setMemberName(rs.getString("member_name"));
        checkIn.setMemberNumber(rs.getString("member_number"));
        checkIn.setMemberPhone(rs.getString("member_phone"));
        checkIn.setCardNumber(rs.getString("card_number"));
        checkIn.setCardTypeName(rs.getString("card_type_name"));
        checkIn.setCardKind(rs.getString("card_kind"));
        return checkIn;
    }
}