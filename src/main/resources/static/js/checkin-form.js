document.addEventListener('DOMContentLoaded', function () {
    var keywordInput = document.getElementById('checkinKeyword');
    if (keywordInput && window.location.search === '') {
        keywordInput.focus();
    }

    var form = document.getElementById('checkInForm');
    var button = document.getElementById('checkInButton');
    if (!form || !button) {
        return;
    }

    form.addEventListener('submit', function (event) {
        var selected = form.querySelector('input[name="cardId"]:checked');
        if (!selected) {
            event.preventDefault();
            window.alert('请选择本次打卡使用的会员卡');
            return;
        }
        button.disabled = true;
        button.textContent = '正在打卡...';
    });
});