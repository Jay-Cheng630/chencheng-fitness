-- 首次启动且套餐表为空时写入默认套餐，已有记录时不重复插入
INSERT INTO plans (name, kind, price_cents, valid_days, total_uses, active)
SELECT '月卡', '期限卡', 19900, 30, NULL, TRUE
WHERE NOT EXISTS (SELECT 1 FROM plans WHERE name = '月卡');

INSERT INTO plans (name, kind, price_cents, valid_days, total_uses, active)
SELECT '季卡', '期限卡', 49900, 90, NULL, TRUE
WHERE NOT EXISTS (SELECT 1 FROM plans WHERE name = '季卡');

INSERT INTO plans (name, kind, price_cents, valid_days, total_uses, active)
SELECT '年卡', '期限卡', 169900, 365, NULL, TRUE
WHERE NOT EXISTS (SELECT 1 FROM plans WHERE name = '年卡');

INSERT INTO plans (name, kind, price_cents, valid_days, total_uses, active)
SELECT '十次卡', '次卡', 29900, 90, 10, TRUE
WHERE NOT EXISTS (SELECT 1 FROM plans WHERE name = '十次卡');