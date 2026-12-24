package com.chencheng.fitness.repository;

import com.chencheng.fitness.model.Member;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.util.List;
import java.util.Optional;

@Repository
public class MemberRepository {

    private static final String COLUMNS =
            "id, member_number, name, phone, gender, note, active, registered_at";

    private final JdbcTemplate jdbcTemplate;

    public MemberRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Member> search(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return jdbcTemplate.query(
                    "SELECT " + COLUMNS + " FROM members ORDER BY id DESC",
                    this::mapRow);
        }
        String like = "%" + keyword.trim() + "%";
        return jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM members "
                        + "WHERE name LIKE ? OR phone LIKE ? OR member_number LIKE ? ORDER BY id DESC",
                this::mapRow,
                like, like, like);
    }

    public List<Member> searchPage(String keyword, int limit, int offset) {
        if (keyword == null || keyword.isBlank()) {
            return jdbcTemplate.query(
                    "SELECT " + COLUMNS + " FROM members ORDER BY id DESC LIMIT ? OFFSET ?",
                    this::mapRow, limit, offset);
        }
        String like = "%" + keyword.trim() + "%";
        return jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM members "
                        + "WHERE name LIKE ? OR phone LIKE ? OR member_number LIKE ? "
                        + "ORDER BY id DESC LIMIT ? OFFSET ?",
                this::mapRow, like, like, like, limit, offset);
    }

    public int count(String keyword) {
        Integer count;
        if (keyword == null || keyword.isBlank()) {
            count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM members", Integer.class);
        } else {
            String like = "%" + keyword.trim() + "%";
            count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM members "
                            + "WHERE name LIKE ? OR phone LIKE ? OR member_number LIKE ?",
                    Integer.class, like, like, like);
        }
        return count == null ? 0 : count;
    }

    public Optional<Member> findById(long id) {
        List<Member> list = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM members WHERE id = ?",
                this::mapRow, id);
        return list.stream().findFirst();
    }

    public Optional<Member> findByPhone(String phone) {
        List<Member> list = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM members WHERE phone = ?",
                this::mapRow, phone);
        return list.stream().findFirst();
    }

    public Optional<Member> findByPhoneOrMemberNumber(String keyword) {
        List<Member> list = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM members WHERE phone = ? OR UPPER(member_number) = UPPER(?)",
                this::mapRow, keyword, keyword);
        return list.stream().findFirst();
    }

    public long insert(Member member) {
        String sql = "INSERT INTO members (member_number, name, phone, gender, note, active) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, new String[]{"ID"});
            ps.setString(1, member.getMemberNumber());
            ps.setString(2, member.getName());
            ps.setString(3, member.getPhone());
            ps.setString(4, member.getGender());
            ps.setString(5, member.getNote());
            ps.setBoolean(6, member.getActive());
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("未能获取新会员的主键");
        }
        return key.longValue();
    }

    public int update(Member member) {
        return jdbcTemplate.update(
                "UPDATE members SET name = ?, phone = ?, gender = ?, note = ? WHERE id = ?",
                member.getName(), member.getPhone(), member.getGender(), member.getNote(), member.getId());
    }

    public int updateActive(long id, boolean active) {
        return jdbcTemplate.update("UPDATE members SET active = ? WHERE id = ?", active, id);
    }

    private Member mapRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Member member = new Member();
        member.setId(rs.getLong("id"));
        member.setMemberNumber(rs.getString("member_number"));
        member.setName(rs.getString("name"));
        member.setPhone(rs.getString("phone"));
        member.setGender(rs.getString("gender"));
        member.setNote(rs.getString("note"));
        member.setActive(rs.getBoolean("active"));
        member.setRegisteredAt(rs.getTimestamp("registered_at").toLocalDateTime());
        return member;
    }
}