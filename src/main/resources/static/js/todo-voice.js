(() => {
    const Recognition = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!Recognition) return;

    document.querySelectorAll('[data-voice-button]').forEach(button => {
        const input = document.getElementById(button.getAttribute('aria-controls'));
        const status = document.getElementById(button.dataset.voiceStatus);
        if (!input || !status) return;
        let recognition;
        let active = false;
        let failed = false;
        let original = '';
        let confirmed = '';

        const reset = () => {
            active = false;
            button.disabled = false;
            button.textContent = '🎤 音声入力';
            button.setAttribute('aria-pressed', 'false');
        };
        const cancel = () => {
            if (!active) return;
            const current = recognition;
            recognition = null;
            current.abort();
            reset();
            status.textContent = '';
        };

        button.hidden = false;
        button.addEventListener('click', () => {
            if (active) {
                button.disabled = true;
                recognition.stop();
                return;
            }
            if (input.disabled || input.readOnly) return;
            try {
                const current = new Recognition();
                recognition = current;
                current.lang = 'ja-JP';
                current.continuous = true;
                current.interimResults = true;
                original = input.value;
                confirmed = '';
                failed = false;
                current.onresult = event => {
                    if (recognition !== current) return;
                    let interim = '';
                    confirmed = '';
                    for (let i = 0; i < event.results.length; i++) {
                        const result = event.results[i];
                        if (result.isFinal) confirmed += result[0].transcript;
                        else interim += result[0].transcript;
                    }
                    input.value = original + confirmed;
                    input.dispatchEvent(new Event('input', { bubbles: true }));
                    status.textContent = interim ? `認識中：${interim}` : '音声を聞き取っています…';
                };
                current.onerror = event => {
                    if (recognition !== current) return;
                    failed = true;
                    const messages = {
                        'not-allowed': 'マイクの使用が許可されていません。ブラウザの設定を確認してください。',
                        'service-not-allowed': '音声認識サービスの使用が許可されていません。',
                        'audio-capture': 'マイクが見つかりません。接続を確認してください。',
                        'no-speech': '音声を認識できませんでした。もう一度お試しください。',
                        'network': '音声認識の通信に失敗しました。もう一度お試しください。'
                    };
                    status.textContent = messages[event.error] || '音声認識に失敗しました。もう一度お試しください。';
                };
                current.onend = () => {
                    if (recognition !== current) return;
                    recognition = null;
                    reset();
                    if (!failed) status.textContent = confirmed ? '音声入力が完了しました。' : '音声入力を終了しました。';
                };
                current.start();
                active = true;
                button.textContent = '■ 音声入力を停止';
                button.setAttribute('aria-pressed', 'true');
                status.textContent = '音声を聞き取っています…';
            } catch (error) {
                recognition = null;
                reset();
                status.textContent = '音声入力を開始できませんでした。マイクの設定を確認してください。';
            }
        });
        // Stop late recognition results from overwriting manual edits or a submitted task.
        input.addEventListener('input', event => { if (event.isTrusted) cancel(); });
        input.form?.addEventListener('submit', cancel, true);
        input.form?.addEventListener('reset', cancel);
        window.addEventListener('pagehide', cancel);
    });
})();
