// Без JavaScript всё работает обычными формами; здесь только удобство.
document.addEventListener('submit', async (event) => {
    const form = event.target;
    if (form.dataset.confirm && !confirm(form.dataset.confirm)) {
        event.preventDefault();
        return;
    }
    if (!form.matches('[data-cart]')) return;

    // Меняем корзину без перезагрузки, чтобы каталог не прыгал наверх.
    event.preventDefault();
    if (document.body.dataset.busy) return;
    document.body.dataset.busy = '1';
    const focusId = event.submitter?.id;
    try {
        // Ответ-перенаправление не открываем: сообщение должно попасть на текущую страницу.
        const saved = await fetch(form.action, {
            method: 'POST', body: new FormData(form, event.submitter), redirect: 'manual'
        });
        if (saved.type !== 'opaqueredirect') throw new Error('cart ' + saved.status);
        const page = await fetch(location.href);
        if (!page.ok) throw new Error('page ' + page.status);
        const fresh = new DOMParser().parseFromString(await page.text(), 'text/html');
        for (const id of ['main', 'cart-link']) {
            document.getElementById(id).replaceWith(fresh.getElementById(id));
        }
        const product = focusId?.split('-')[1];
        const target = document.getElementById(focusId);
        (target && !target.disabled ? target
            : document.getElementById('plus-' + product) ?? document.getElementById('add-' + product))?.focus();
        document.getElementById('live').textContent =
            document.querySelector('.flash')?.textContent.trim() ?? document.getElementById('cart-link').textContent;
        document.querySelector('.flash')?.scrollIntoView({block: 'nearest'});
    } catch {
        location.reload();
    } finally {
        delete document.body.dataset.busy;
    }
});
