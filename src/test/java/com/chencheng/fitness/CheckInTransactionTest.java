package com.chencheng.fitness;

import com.chencheng.fitness.model.CardType;
import com.chencheng.fitness.model.CheckIn;
import com.chencheng.fitness.model.Member;
import com.chencheng.fitness.model.MemberCard;
import com.chencheng.fitness.service.CardTypeService;
import com.chencheng.fitness.service.CheckInService;
import com.chencheng.fitness.service.MemberCardService;
import com.chencheng.fitness.service.MemberService;
import com.chencheng.fitness.support.BusinessTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 使用独立内存库且不加 @Transactional：每次调用 CheckInService 都会真实提交或回滚，
 * 用来验证并发打卡只成功一次，以及扣次后写记录失败时事务回滚。
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:checkintx;DB_CLOSE_DELAY=-1")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CheckInTransactionTest {

    @Autowired
    private MemberService memberService;

    @Autowired
    private CardTypeService cardTypeService;

    @Autowired
    private MemberCardService memberCardService;

    @Autowired
    private CheckInService checkInService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void concurrentCheckInsForSameMemberOnlyOneSucceedsAndDeductsOnce() throws Exception {
        CardType countType = cardTypeService.createCardType("并发测试次卡", "次卡", "100.00", 365, 5);
        Member member = memberService.createMember("并发打卡会员", "13800138060", "男", "");
        MemberCard card = memberCardService.purchase(
                member.getId(), countType.getId(), null, null, "现金", "", "concurrent-buy-1", false);

        int threadCount = 4;
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();
        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    CheckIn checkIn = checkInService.checkIn(card.getId(), "concurrent-check-" + index);
                    return "OK:" + checkIn.getId();
                } catch (Exception e) {
                    return "ERR:" + e.getClass().getSimpleName() + ":" + e.getMessage();
                }
            }));
        }
        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        int successCount = 0;
        int errorCount = 0;
        for (Future<String> future : futures) {
            String result = future.get(15, TimeUnit.SECONDS);
            if (result.startsWith("OK:")) {
                successCount++;
            } else {
                errorCount++;
                assertThat(result).contains("今天已经打过卡");
            }
        }
        pool.shutdownNow();

        assertThat(successCount).isEqualTo(1);
        assertThat(errorCount).isEqualTo(threadCount - 1);
        assertThat(memberCardService.getCard(card.getId()).getRemainingUses()).isEqualTo(4);
        assertThat(checkInService.listByMember(member.getId())).hasSize(1);
    }

    @Test
    void failedInsertAfterDeductionRollsBackRemainingUses() {
        CardType countType = cardTypeService.createCardType("回滚测试次卡", "次卡", "100.00", 365, 3);
        Member memberA = memberService.createMember("回滚测试会员A", "13800138061", "男", "");
        Member memberB = memberService.createMember("回滚测试会员B", "13800138062", "女", "");
        MemberCard cardA = memberCardService.purchase(
                memberA.getId(), countType.getId(), null, null, "现金", "", "rollback-buy-a", false);
        MemberCard cardB = memberCardService.purchase(
                memberB.getId(), countType.getId(), null, null, "现金", "", "rollback-buy-b", false);

        LocalDate today = BusinessTime.today();
        // 先在数据库里占用会员A今天的 day_key（记录日期设为昨天，不会触发按会员和日期的重复检查），
        // 让会员A打卡时先扣次成功、再插入打卡记录时因 day_key 唯一约束失败，验证扣次被事务回滚
        jdbcTemplate.update(
                "INSERT INTO check_ins (card_id, member_id, check_in_time, check_in_date, day_key, "
                        + "remaining_uses_after, request_token) VALUES (?, ?, CURRENT_TIMESTAMP, ?, ?, NULL, ?)",
                cardB.getId(), memberB.getId(), Date.valueOf(today.minusDays(1)),
                memberA.getId() + ":" + today, "occupied-day-key");

        assertThat(memberCardService.getCard(cardA.getId()).getRemainingUses()).isEqualTo(3);
        assertThatThrownBy(() -> checkInService.checkIn(cardA.getId(), "rollback-check-1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("今天已经打过卡");

        assertThat(memberCardService.getCard(cardA.getId()).getRemainingUses()).isEqualTo(3);
        assertThat(checkInService.listByMember(memberA.getId())).isEmpty();
        assertThat(checkInService.listByMember(memberB.getId())).hasSize(1);
    }
}