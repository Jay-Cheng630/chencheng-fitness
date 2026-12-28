package com.chencheng.fitness.repository;

import com.chencheng.fitness.model.MemberCard;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class MemberCardRepository {

    private static final String COLUMNS =
            "id, card_number, member_id, card_type_id, card_type_name, card_kind, price_cents, "
                    + "valid_days, total_uses, remaining_uses, start_date, end_date, status, created_at";

    private final JdbcTemplate jdbcTemplate;

    public MemberCardRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<MemberCard> findById(long id) {
        List<MemberCard> list = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM member_cards WHERE id = ?",
                this::mapRow, id);
        return list.stream().findFirst();
    }

    public List<MemberCard> findByMemberId(long memberId) {
        return jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM member_cards WHERE member_id = ? ORDER BY id DESC",
                this::mapRow, memberId);
    }

    public List<MemberCard> findAll() {
        return jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM member_cards ORDER BY id DESC",
                this::mapRow);
    }

    public int countByMemberId(long memberId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM member_cards WHERE member_id = ?",
                Integer.class, memberId);
        return count == null ? 0 : count;
    }

    public boolean existsByMemberAndType(long memberId, long cardTypeId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM member_cards WHERE member_id = ? AND card_type_id = ?",
                Integer.class, memberId, cardTypeId);
        return count != null && count > 0;
    }

    /**
     * 有效会员：会员状态正常，并且至少有一张当前在有效期内、可用的会员卡。
     * 次卡还要有剩余次数，期限卡只要在有效期内即可。
     */
    public int countValidMembers(LocalDate today) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(DISTINCT c.member_id) FROM member_cards c "
                        + "JOIN members m ON c.member_id = m.id "
                        + "WHERE m.active = TRUE AND c.status = '正常' "
                        + "AND c.start_date <= ? AND c.end_date >= ? "
                        + "AND (c.card_kind = '期限卡' OR COALESCE(c.remaining_uses, 0) > 0)",
                Integer.class, Date.valueOf(today), Date.valueOf(today));
        return count == null ? 0 : count;
    }

    public int countExpiringMembers(LocalDate today, LocalDate until) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(DISTINCT c.member_id) FROM member_cards c "
                        + "JOIN members m ON c.member_id = m.id "
                        + "WHERE m.active = TRUE AND c.status = '正常' "
                        + "AND c.start_date <= ? AND c.end_date >= ? AND c.end_date <= ? "
                        + "AND (c.card_kind = '期限卡' OR COALESCE(c.remaining_uses, 0) > 0)",
                Integer.class, Date.valueOf(today), Date.valueOf(today), Date.valueOf(until));
        return count == null ? 0 : count;
    }

    /**
     * 即将到期会员列表，按会员合并，同一会员多张卡快到期时只显示一行和最早到期日。
     */
    public List<MemberCard> findExpiringMembers(LocalDate today, LocalDate until, int limit) {
        return jdbcTemplate.query(
                "SELECT c.member_id, m.member_number, m.name AS member_name, m.phone AS member_phone, "
                        + "MIN(c.end_date) AS end_date, COUNT(*) AS expiring_card_count "
                        + "FROM member_cards c JOIN members m ON c.member_id = m.id "
                        + "WHERE m.active = TRUE AND c.status = '正常' "
                        + "AND c.start_date <= ? AND c.end_date >= ? AND c.end_date <= ? "
                        + "AND (c.card_kind = '期限卡' OR COALESCE(c.remaining_uses, 0) > 0) "
                        + "GROUP BY c.member_id, m.member_number, m.name, m.phone "
                        + "ORDER BY MIN(c.end_date) ASC, c.member_id ASC LIMIT ?",
                this::mapExpiringRow,
                Date.valueOf(today), Date.valueOf(today), Date.valueOf(until), limit);
    }

    public Optional<MemberCard> findLatestByMemberAndType(long memberId, long cardTypeId) {
        List<MemberCard> list = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM member_cards "
                        + "WHERE member_id = ? AND card_type_id = ? AND card_kind = '次卡' "
                        + "ORDER BY id DESC FETCH FIRST 1 ROWS ONLY",
                this::mapRow, memberId, cardTypeId);
        return list.stream().findFirst();
    }

    public long insert(MemberCard card) {
        String sql = "INSERT INTO member_cards (card_number, member_id, card_type_id, card_type_name, "
                + "card_kind, price_cents, valid_days, total_uses, remaining_uses, start_date, end_date, status) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, new String[]{"ID"});
            ps.setString(1, card.getCardNumber());
            ps.setLong(2, card.getMemberId());
            ps.setLong(3, card.getCardTypeId());
            ps.setString(4, card.getCardTypeName());
            ps.setString(5, card.getCardKind());
            ps.setInt(6, card.getPriceCents());
            ps.setInt(7, card.getValidDays());
            if (card.getTotalUses() == null) {
                ps.setNull(8, java.sql.Types.INTEGER);
            } else {
                ps.setInt(8, card.getTotalUses());
            }
            if (card.getRemainingUses() == null) {
                ps.setNull(9, java.sql.Types.INTEGER);
            } else {
                ps.setInt(9, card.getRemainingUses());
            }
            ps.setDate(10, Date.valueOf(card.getStartDate()));
            ps.setDate(11, Date.valueOf(card.getEndDate()));
            ps.setString(12, card.getStatus());
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("未能获取新会员卡的主键");
        }
        return key.longValue();
    }

    public int renewCountCard(long cardId, int totalUses, int remainingUses,
                              LocalDate startDate, LocalDate endDate, String status) {
        return jdbcTemplate.update(
                "UPDATE member_cards SET total_uses = ?, remaining_uses = ?, start_date = ?, end_date = ?, status = ? "
                        + "WHERE id = ? AND card_kind = '次卡'",
                totalUses, remainingUses, Date.valueOf(startDate), Date.valueOf(endDate), status, cardId);
    }

    public int decrementRemainingUses(long cardId) {
        return jdbcTemplate.update(
                "UPDATE member_cards SET remaining_uses = remaining_uses - 1 "
                        + "WHERE id = ? AND remaining_uses > 0 AND status = '正常'",
                cardId);
    }

    public int updateStatus(long cardId, String status) {
        return jdbcTemplate.update(
                "UPDATE member_cards SET status = ? WHERE id = ?",
                status, cardId);
    }

    private MemberCard mapRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        MemberCard card = new MemberCard();
        card.setId(rs.getLong("id"));
        card.setCardNumber(rs.getString("card_number"));
        card.setMemberId(rs.getLong("member_id"));
        card.setCardTypeId(rs.getLong("card_type_id"));
        card.setCardTypeName(rs.getString("card_type_name"));
        card.setCardKind(rs.getString("card_kind"));
        card.setPriceCents(rs.getInt("price_cents"));
        card.setValidDays(rs.getInt("valid_days"));
        Object totalUses = rs.getObject("total_uses");
        card.setTotalUses(totalUses == null ? null : ((Number) totalUses).intValue());
        Object remainingUses = rs.getObject("remaining_uses");
        card.setRemainingUses(remainingUses == null ? null : ((Number) remainingUses).intValue());
        card.setStartDate(rs.getObject("start_date", LocalDate.class));
        card.setEndDate(rs.getObject("end_date", LocalDate.class));
        card.setStatus(rs.getString("status"));
        card.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        return card;
    }

    private MemberCard mapExpiringRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        MemberCard card = new MemberCard();
        card.setMemberId(rs.getLong("member_id"));
        card.setMemberNumber(rs.getString("member_number"));
        card.setMemberName(rs.getString("member_name"));
        card.setMemberPhone(rs.getString("member_phone"));
        card.setEndDate(rs.getObject("end_date", LocalDate.class));
        card.setExpiringCardCount(rs.getInt("expiring_card_count"));
        return card;
    }
}