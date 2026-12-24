-- 首次启动且卡种表没有同名卡种时写入演示卡种，已有记录时不重复插入
-- 次卡按次数使用，仍保留有效天数用于过期判断，演示默认 365 天
INSERT INTO card_types (name, kind, price_cents, valid_days, total_uses, active)
SELECT '月卡', '期限卡', 19900, 30, NULL, TRUE
WHERE NOT EXISTS (SELECT 1 FROM card_types WHERE name = '月卡');

INSERT INTO card_types (name, kind, price_cents, valid_days, total_uses, active)
SELECT '季卡', '期限卡', 49900, 90, NULL, TRUE
WHERE NOT EXISTS (SELECT 1 FROM card_types WHERE name = '季卡');

INSERT INTO card_types (name, kind, price_cents, valid_days, total_uses, active)
SELECT '年卡', '期限卡', 159900, 365, NULL, TRUE
WHERE NOT EXISTS (SELECT 1 FROM card_types WHERE name = '年卡');

INSERT INTO card_types (name, kind, price_cents, valid_days, total_uses, active)
SELECT '次卡', '次卡', 29900, 365, 10, TRUE
WHERE NOT EXISTS (SELECT 1 FROM card_types WHERE name = '次卡');