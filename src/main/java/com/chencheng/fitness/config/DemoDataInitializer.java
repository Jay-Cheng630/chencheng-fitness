package com.chencheng.fitness.config;

import com.chencheng.fitness.model.CardType;
import com.chencheng.fitness.model.Member;
import com.chencheng.fitness.model.MemberCard;
import com.chencheng.fitness.service.CardTypeService;
import com.chencheng.fitness.service.CheckInService;
import com.chencheng.fitness.service.MemberCardService;
import com.chencheng.fitness.service.MemberService;
import com.chencheng.fitness.support.BusinessTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 演示模式（--spring.profiles.active=demo）专用：在独立演示库为空时初始化 12 名虚构会员。
 * 正常模式不会加载这个类；演示库已有会员时直接跳过，不重复插入，也不删除已有记录。
 */
@Component
@Profile("demo")
public class DemoDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);

    private final MemberService memberService;
    private final CardTypeService cardTypeService;
    private final MemberCardService memberCardService;
    private final CheckInService checkInService;
    private final JdbcTemplate jdbcTemplate;

    public DemoDataInitializer(MemberService memberService,
                               CardTypeService cardTypeService,
                               MemberCardService memberCardService,
                               CheckInService checkInService,
                               JdbcTemplate jdbcTemplate) {
        this.memberService = memberService;
        this.cardTypeService = cardTypeService;
        this.memberCardService = memberCardService;
        this.checkInService = checkInService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Integer existingMembers = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM members", Integer.class);
        if (existingMembers != null && existingMembers > 0) {
            log.info("演示模式：数据库已有会员数据，跳过演示数据初始化");
            return;
        }

        Map<String, CardType> types = new LinkedHashMap<>();
        for (CardType cardType : cardTypeService.listAll()) {
            types.put(cardType.getName(), cardType);
        }
        CardType monthCard = requiredType(types, "月卡");
        CardType quarterCard = requiredType(types, "季卡");
        CardType yearCard = requiredType(types, "年卡");
        CardType countCard = requiredType(types, "次卡");
        LocalDate today = BusinessTime.today();

        // 1. 正常月卡
        Member zhangWei = memberService.createMember("张伟", "13910010001", "男", "演示：正常月卡");
        purchase(zhangWei, monthCard, today.minusDays(3), "微信", "demo-token-01", "演示月卡");

        // 2. 正常年卡
        Member liNa = memberService.createMember("李娜", "13910010002", "女", "演示：正常年卡");
        purchase(liNa, yearCard, today.minusDays(10), "银行卡", "demo-token-02", "演示年卡");

        // 3. 即将过期：2 天后到期
        Member wangFang = memberService.createMember("王芳", "13910010003", "女", "演示：即将过期");
        purchase(wangFang, monthCard, today.minusDays(27), "支付宝", "demo-token-03", "演示即将过期月卡");

        // 4. 已经过期：11 天前到期
        Member liuQiang = memberService.createMember("刘强", "13910010004", "男", "演示：已经过期");
        purchase(liuQiang, monthCard, today.minusDays(40), "现金", "demo-token-04", "演示已过期月卡");

        // 5. 次卡剩余 1 次
        Member chenJing = memberService.createMember("陈静", "13910010005", "女", "演示：次卡剩余 1 次");
        MemberCard oneUseCard = purchase(chenJing, countCard, today.minusDays(20), "微信", "demo-token-05", "演示次卡剩余 1 次");
        jdbcTemplate.update("UPDATE member_cards SET remaining_uses = ? WHERE id = ?", 1, oneUseCard.getId());

        // 6. 次卡耗尽：剩余 0 次，状态已用完
        Member yangYang = memberService.createMember("杨洋", "13910010006", "男", "演示：次卡耗尽");
        MemberCard exhaustedCard = purchase(yangYang, countCard, today.minusDays(60), "支付宝", "demo-token-06", "演示次卡已用完");
        jdbcTemplate.update("UPDATE member_cards SET remaining_uses = ?, status = ? WHERE id = ?", 0, "已用完", exhaustedCard.getId());

        // 7. 未办卡
        memberService.createMember("赵敏", "13910010007", "女", "演示：未办卡");

        // 8. 暂停会员：有有效月卡，但会员状态已停用
        Member huangLei = memberService.createMember("黄磊", "13910010008", "男", "演示：暂停会员");
        purchase(huangLei, monthCard, today.minusDays(5), "现金", "demo-token-08", "演示暂停会员月卡");
        memberService.toggleActive(huangLei.getId());

        // 9. 当天已经打卡：月卡有效，并写入一条今天的打卡记录
        Member zhouJie = memberService.createMember("周杰", "13910010009", "男", "演示：当天已经打卡");
        MemberCard zhouCard = purchase(zhouJie, monthCard, today.minusDays(15), "微信", "demo-token-09", "演示当天已打卡月卡");
        checkInService.checkIn(zhouCard.getId(), "demo-checkin-zhoujie");

        // 10. 能够正常续费：先办过期月卡，今天续费生成当前有效月卡，可直接再次续费
        Member wuTing = memberService.createMember("吴婷", "13910010010", "女", "演示：能够正常续费");
        purchase(wuTing, monthCard, today.minusDays(35), "现金", "demo-token-10", "演示首次月卡");
        purchase(wuTing, monthCard, null, "微信", "demo-token-11", "演示续费月卡");

        // 11. 多张卡：同时持有月卡和次卡（次卡剩余 3 次），打卡时必须明确选卡
        Member sunYue = memberService.createMember("孙悦", "13910010011", "女", "演示：月卡加次卡，剩余 3 次");
        purchase(sunYue, monthCard, today.minusDays(4), "支付宝", "demo-token-12", "演示月卡");
        MemberCard multiUseCard = purchase(sunYue, countCard, today.minusDays(2), "微信", "demo-token-13", "演示次卡");
        jdbcTemplate.update("UPDATE member_cards SET remaining_uses = ? WHERE id = ?", 3, multiUseCard.getId());

        // 12. 正常季卡
        Member zhengHao = memberService.createMember("郑浩", "13910010012", "男", "演示：正常季卡");
        purchase(zhengHao, quarterCard, today.minusDays(2), "现金", "demo-token-14", "演示季卡");

        Integer cardCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM member_cards", Integer.class);
        Integer transactionCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM transactions", Integer.class);
        Integer checkInCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM check_ins", Integer.class);
        log.info("演示模式：已初始化 12 名虚构会员、{} 张会员卡、{} 笔交易、{} 条打卡记录（日期基准 {}）",
                cardCount, transactionCount, checkInCount, today);
    }

    private MemberCard purchase(Member member, CardType cardType, LocalDate startDate,
                                String paymentMethod, String requestToken, String note) {
        return memberCardService.purchase(
                member.getId(), cardType.getId(), startDate, null, paymentMethod, note, requestToken, false);
    }

    private CardType requiredType(Map<String, CardType> types, String name) {
        CardType cardType = types.get(name);
        if (cardType == null) {
            throw new IllegalStateException("演示模式缺少默认卡种：" + name);
        }
        return cardType;
    }
}