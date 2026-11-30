(() => {
    'use strict';
    const tags = ['p', 'br', 'hr', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6',
        'strong', 'em', 'ul', 'ol', 'li', 'blockquote', 'pre', 'code', 'a'];
    document.querySelectorAll('[data-memo-editor]').forEach(editor => {
        const input = editor.querySelector('textarea');
        const preview = editor.querySelector('[data-memo-preview]');
        const status = editor.querySelector('[data-memo-status]');
        const render = () => {
            if (!window.marked || !window.DOMPurify || !window.DOMPurify.isSupported) {
                preview.textContent = input.value;
                status.textContent = 'プレビューを読み込めませんでした。入力内容は保存できます。';
                return;
            }
            try {
                const html = window.marked.parse(input.value, { gfm: false, breaks: false, async: false });
                // Never insert marked output directly into the document.
                const safe = window.DOMPurify.sanitize(html, {
                    ALLOWED_TAGS: tags, ALLOWED_ATTR: ['href', 'title'],
                    ALLOW_DATA_ATTR: false, ALLOW_ARIA_ATTR: false,
                    ALLOWED_URI_REGEXP: /^(?:(?:https?|mailto):|[^a-z]|[a-z+.-]+(?:[^a-z+.:\-]|$))/i
                });
                preview.innerHTML = safe;
                status.textContent = '';
            } catch (error) {
                preview.textContent = input.value;
                status.textContent = 'プレビューを表示できません。入力内容は保存できます。';
            }
        };
        input.addEventListener('input', render);
        editor.querySelectorAll('[data-memo-action]').forEach(button => {
            button.addEventListener('click', () => {
                let start = input.selectionStart;
                let end = input.selectionEnd;
                let selected = input.value.slice(start, end);
                let replacement;
                let offset = 0;
                switch (button.dataset.memoAction) {
                    case 'bold':
                        selected = selected || '太字';
                        replacement = '**' + selected + '**';
                        offset = 2;
                        break;
                    case 'link':
                        selected = selected || 'リンク';
                        replacement = '[' + selected + '](https://example.com)';
                        offset = 1;
                        break;
                    case 'list':
                        start = input.value.lastIndexOf('\n', start - 1) + 1;
                        selected = input.value.slice(start, end) || '項目';
                        replacement = selected.split('\n').map(line => '- ' + line).join('\n');
                        selected = replacement;
                        break;
                    default: return;
                }
                if (input.value.length - (end - start) + replacement.length > input.maxLength) {
                    status.textContent = 'Markdownメモは16000文字以内で入力してください。';
                    return;
                }
                input.setRangeText(replacement, start, end, 'end');
                input.focus();
                input.setSelectionRange(start + offset, start + offset + selected.length);
                input.dispatchEvent(new Event('input', { bubbles: true }));
            });
        });
        render();
    });
})();
