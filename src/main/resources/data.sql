-- 只在卡种表完全为空时写入 4 个默认演示卡种；已有任何卡种（即使改过名字）都不再重复插入
-- 次卡按次数使用，仍保留有效天数用于过期判断，演示默认 365 天
INSERT INTO card_types (name, kind, price_cents, valid_days, total_uses, active)
SELECT '月卡', '期限卡', 19900, 30, CAST(NULL AS INT), TRUE WHERE NOT EXISTS (SELECT 1 FROM card_types)
UNION ALL
SELECT '季卡', '期限卡', 49900, 90, CAST(NULL AS INT), TRUE WHERE NOT EXISTS (SELECT 1 FROM card_types)
UNION ALL
SELECT '年卡', '期限卡', 159900, 365, CAST(NULL AS INT), TRUE WHERE NOT EXISTS (SELECT 1 FROM card_types)
UNION ALL
SELECT '次卡', '次卡', 29900, 365, 10, TRUE WHERE NOT EXISTS (SELECT 1 FROM card_types);