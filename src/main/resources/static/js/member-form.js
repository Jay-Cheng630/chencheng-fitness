(function () {
    var form = document.getElementById('memberForm');
    if (!form) {
        return;
    }

    var nameInput = document.getElementById('name');
    var phoneInput = document.getElementById('phone');
    var nameHint = document.getElementById('nameHint');
    var phoneHint = document.getElementById('phoneHint');

    function checkName() {
        var value = nameInput.value.trim();
        if (!value) {
            nameHint.textContent = '请填写会员姓名';
            nameHint.classList.add('error');
            return false;
        }
        if (value.length > 50) {
            nameHint.textContent = '会员姓名不能超过50个字';
            nameHint.classList.add('error');
            return false;
        }
        nameHint.textContent = '';
        nameHint.classList.remove('error');
        return true;
    }

    function checkPhone() {
        var value = phoneInput.value.trim();
        if (!/^1[3-9]\d{9}$/.test(value)) {
            phoneHint.textContent = '请输入有效的11位手机号';
            phoneHint.classList.add('error');
            return false;
        }
        phoneHint.textContent = '';
        phoneHint.classList.remove('error');
        return true;
    }

    nameInput.addEventListener('blur', checkName);
    phoneInput.addEventListener('blur', checkPhone);
    nameInput.addEventListener('input', checkName);
    phoneInput.addEventListener('input', checkPhone);

    form.addEventListener('submit', function (event) {
        var nameOk = checkName();
        var phoneOk = checkPhone();
        if (!nameOk || !phoneOk) {
            event.preventDefault();
        }
    });
})();