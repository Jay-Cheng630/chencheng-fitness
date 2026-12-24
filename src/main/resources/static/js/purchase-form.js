function currentCardTypeOption() {
    var select = document.getElementById('cardTypeId');
    if (!select || select.selectedIndex < 0) {
        return null;
    }
    return select.options[select.selectedIndex];
}

function updateCardTypeInfo() {
    var option = currentCardTypeOption();
    var info = document.getElementById('cardTypeInfo');
    if (!option || !info) {
        return;
    }
    var kind = option.getAttribute('data-kind');
    if (kind === '次卡') {
        info.textContent = '次卡：本次增加 ' + option.getAttribute('data-total-uses')
            + ' 次，有效天数 ' + option.getAttribute('data-valid-days') + ' 天（用于判断过期）。';
    } else {
        info.textContent = '期限卡：有效期 ' + option.getAttribute('data-valid-days')
            + ' 天，办理当天算第一天；续费日期由系统按规则自动计算。';
    }
}

document.addEventListener('DOMContentLoaded', function () {
    var select = document.getElementById('cardTypeId');
    var amount = document.getElementById('amountYuan');
    var form = document.getElementById('purchaseForm');
    var submitButton = document.getElementById('submitButton');

    if (select && amount) {
        select.addEventListener('change', function () {
            var option = currentCardTypeOption();
            if (option) {
                amount.value = option.getAttribute('data-price');
            }
            updateCardTypeInfo();
        });
        updateCardTypeInfo();
    }

    if (form && submitButton) {
        form.addEventListener('submit', function () {
            submitButton.disabled = true;
            submitButton.textContent = '正在保存...';
        });
    }
});