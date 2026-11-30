(() => {
    'use strict';
    document.querySelectorAll('[data-rich-text-editor]').forEach(container => {
        const field = container.querySelector('[data-rich-text-field]');
        const editor = container.querySelector('[data-rich-text-surface]');
        const fallback = container.querySelector('[data-rich-text-fallback]');
        const form = container.closest('form');
        if (typeof Quill === 'undefined' || typeof DOMPurify === 'undefined') return;
        const quill = new Quill(editor, {
            theme: 'snow',
            formats: ['bold', 'italic', 'list', 'header', 'link', 'code-block'],
            modules: { toolbar: [
                ['bold', 'italic'],
                [{ list: 'ordered' }, { list: 'bullet' }],
                [{ header: [1, 2, 3, false] }],
                ['link', 'code-block']
            ] }
        });
        // DOMPurify also protects the editor when reloading untrusted validation input.
        // Load initial content without moving focus into the description editor.
        const initialContent = quill.clipboard.convert({ html: DOMPurify.sanitize(field.value) });
        quill.setContents(initialContent, 'silent');
        field.disabled = false;
        fallback.disabled = true;
        fallback.hidden = true;
        quill.root.setAttribute('aria-label', 'タスク説明');
        form.addEventListener('submit', () => {
            field.value = quill.getText().trim() === '' ? '' : quill.getSemanticHTML();
        });
    });
})();
