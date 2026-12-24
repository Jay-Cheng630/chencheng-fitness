function updateTotalUsesField() {
    var kind = document.getElementById('kind');
    var group = document.getElementById('totalUsesGroup');
    var input = document.getElementById('totalUses');
    if (!kind || !group || !input) {
        return;
    }
    var isCountCard = kind.value === '次卡';
    group.style.display = isCountCard ? '' : 'none';
    input.disabled = !isCountCard;
}

document.addEventListener('DOMContentLoaded', function () {
    var kind = document.getElementById('kind');
    if (kind) {
        kind.addEventListener('change', updateTotalUsesField);
    }
    updateTotalUsesField();
});