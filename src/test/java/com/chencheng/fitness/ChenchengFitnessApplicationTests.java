package com.chencheng.fitness;

import com.chencheng.fitness.config.DemoDataInitializer;
import com.chencheng.fitness.service.CardTypeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ChenchengFitnessApplicationTests {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private CardTypeService cardTypeService;

    @Test
    void contextLoads() {
        // 正常模式只初始化 4 个默认卡种，不加载演示数据初始化器，不写入演示会员
        assertThat(cardTypeService.listAll()).hasSize(4);
        assertThat(applicationContext.getBeansOfType(DemoDataInitializer.class)).isEmpty();
    }
}