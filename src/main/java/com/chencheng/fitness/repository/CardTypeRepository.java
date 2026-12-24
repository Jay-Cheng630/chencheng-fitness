package com.chencheng.fitness.repository;

import com.chencheng.fitness.model.CardType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.util.List;
import java.util.Optional;

@Repository
public class CardTypeRepository {

    private static final String COLUMNS =
            "id, name, kind, price_cents, valid_days, total_uses, active, created_at";

    private final JdbcTemplate jdbcTemplate;

    public CardTypeRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<CardType> findAll() {
        return jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM card_types ORDER BY id",
                this::mapRow);
    }

    public List<CardType> findActive() {
        return jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM card_types WHERE active = TRUE ORDER BY id",
                this::mapRow);
    }

    public Optional<CardType> findById(long id) {
        List<CardType> list = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM card_types WHERE id = ?",
                this::mapRow, id);
        return list.stream().findFirst();
    }

    public Optional<CardType> findByName(String name) {
        List<CardType> list = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM card_types WHERE name = ?",
                this::mapRow, name);
        return list.stream().findFirst();
    }

    public boolean existsByNameExcludingId(String name, long excludeId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM card_types WHERE name = ? AND id <> ?",
                Integer.class, name, excludeId);
        return count != null && count > 0;
    }

    public long insert(CardType cardType) {
        String sql = "INSERT INTO card_types (name, kind, price_cents, valid_days, total_uses, active) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, new String[]{"ID"});
            ps.setString(1, cardType.getName());
            ps.setString(2, cardType.getKind());
            ps.setInt(3, cardType.getPriceCents());
            ps.setInt(4, cardType.getValidDays());
            if (cardType.getTotalUses() == null) {
                ps.setNull(5, java.sql.Types.INTEGER);
            } else {
                ps.setInt(5, cardType.getTotalUses());
            }
            ps.setBoolean(6, cardType.getActive());
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("未能获取新卡种的主键");
        }
        return key.longValue();
    }

    public int update(CardType cardType) {
        return jdbcTemplate.update(
                "UPDATE card_types SET name = ?, kind = ?, price_cents = ?, valid_days = ?, total_uses = ? WHERE id = ?",
                cardType.getName(),
                cardType.getKind(),
                cardType.getPriceCents(),
                cardType.getValidDays(),
                cardType.getTotalUses(),
                cardType.getId());
    }

    public int updateActive(long id, boolean active) {
        return jdbcTemplate.update("UPDATE card_types SET active = ? WHERE id = ?", active, id);
    }

    private CardType mapRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        CardType cardType = new CardType();
        cardType.setId(rs.getLong("id"));
        cardType.setName(rs.getString("name"));
        cardType.setKind(rs.getString("kind"));
        cardType.setPriceCents(rs.getInt("price_cents"));
        cardType.setValidDays(rs.getInt("valid_days"));
        Object totalUses = rs.getObject("total_uses");
        cardType.setTotalUses(totalUses == null ? null : ((Number) totalUses).intValue());
        cardType.setActive(rs.getBoolean("active"));
        cardType.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        return cardType;
    }
}