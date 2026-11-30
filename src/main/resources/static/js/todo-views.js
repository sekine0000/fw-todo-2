(() => {
    const view = document.getElementById('todo-view');
    const controls = document.getElementById('todo-view-controls');
    if (!view || !controls) return;

    const modes = ['list', 'grid', 'table'];
    const storageKey = 'todo-view-mode';
    const buttons = [...controls.querySelectorAll('[data-todo-view]')];
    const headers = [...view.querySelectorAll('thead th')];
    // Keep the same rows and form controls in all views, including quick-added tasks.
    const labelCells = () => {
        view.querySelectorAll('tbody tr').forEach(row => {
            [...row.cells].forEach((cell, index) => {
                cell.dataset.label = headers[index].textContent.trim();
                cell.classList.toggle('todo-selection-cell', !!cell.querySelector('.todo-select'));
            });
        });
    };
    headers.forEach(header => {
        if (header.querySelector('#select-all')) header.classList.add('todo-selection-heading');
    });
    const applyMode = mode => {
        modes.forEach(name => view.classList.toggle(`view-${name}`, name === mode));
        buttons.forEach(button => {
            button.setAttribute('aria-pressed', String(button.dataset.todoView === mode));
        });
    };

    let initialMode = 'table';
    try {
        const saved = localStorage.getItem(storageKey);
        if (modes.includes(saved)) initialMode = saved;
    } catch {
        // View switching still works when browser storage is unavailable.
    }
    labelCells();
    applyMode(initialMode);
    controls.hidden = false;
    buttons.forEach(button => button.addEventListener('click', () => {
        const mode = button.dataset.todoView;
        applyMode(mode);
        try {
            localStorage.setItem(storageKey, mode);
        } catch {
            // Keep the selected view for this page even if it cannot be saved.
        }
    }));
    document.addEventListener('todo:added', labelCells);
    document.addEventListener('todo:synced', labelCells);
})();
