/* 공통 스크립트 */
(function () {
    const App = window.App = {};

    App.esc = function (s) {
        return String(s == null ? '' : s).replace(/[&<>"']/g, c => ({
            '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
        }[c]));
    };

    App.won = n => (Number(n) || 0).toLocaleString('ko-KR') + '원';

    /** 010-1234-5678 형태로 표시 */
    App.phone = function (v) {
        if (v == null || v === '') return '';
        let d = String(v).replace(/\D/g, '');
        if (d.length === 7 || d.length === 8) {
            d = d.padStart(8, '0');
            return '010-' + d.slice(0, 4) + '-' + d.slice(4);
        }
        if (d.length === 10 && d.startsWith('10')) d = '0' + d;
        if (d.length === 11) return d.slice(0, 3) + '-' + d.slice(3, 7) + '-' + d.slice(7);
        return String(v);
    };

    /** 저장용: 숫자만 남기고 앞의 010 제거 (기존 데이터 형식 유지) */
    App.normalizePhone = function (v) {
        let d = String(v || '').replace(/\D/g, '');
        if (d.length === 11 && d.startsWith('010')) d = d.slice(3);
        return d;
    };

    App.telHref = function (v) {
        const p = App.phone(v);
        return p ? 'tel:' + p.replace(/\D/g, '') : '#';
    };

    App.ymd = function (d) {
        return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0');
    };

    App.parseYmd = function (s) {
        const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(s || '');
        return m ? new Date(+m[1], +m[2] - 1, +m[3]) : null;
    };

    /** "9:30" / "14:00" → 분 (정렬용) */
    App.timeKey = function (t) {
        const m = /^(\d{1,2})\s*:\s*(\d{1,2})/.exec(t || '');
        return m ? (+m[1]) * 60 + (+m[2]) : 9999;
    };

    App.toast = function (msg, type) {
        const el = document.createElement('div');
        el.className = 'toast' + (type === 'error' ? ' error' : '');
        el.textContent = msg;
        document.body.appendChild(el);
        setTimeout(() => { el.style.transition = 'opacity .3s'; el.style.opacity = '0'; }, 2600);
        setTimeout(() => el.remove(), 3000);
    };

    App.isColor = c => !!c && c !== 'black' && window.CSS && CSS.supports('color', c);

    App.open = function (id) {
        const d = document.getElementById(id);
        if (d && typeof d.showModal === 'function' && !d.open) d.showModal();
        return d;
    };

    // ---------- 전역 이벤트 ----------
    document.addEventListener('click', function (e) {
        const opener = e.target.closest('[data-open]');
        if (opener) {
            e.preventDefault();
            e.stopPropagation();
            App.open(opener.dataset.open);
            return;
        }
        const closer = e.target.closest('[data-close]');
        if (closer) {
            const d = closer.closest('dialog');
            if (d) d.close();
            return;
        }
        // dialog 바깥(backdrop) 클릭 시 닫기
        if (e.target.tagName === 'DIALOG') {
            const r = e.target.getBoundingClientRect();
            const inside = e.clientX >= r.left && e.clientX <= r.right && e.clientY >= r.top && e.clientY <= r.bottom;
            if (!inside || e.target.classList.contains('lightbox')) e.target.close();
            return;
        }
        if (e.target.closest('a, button, input, select, textarea, label, form')) return;
        const row = e.target.closest('[data-href]');
        if (row) location.href = row.dataset.href;
    });

    // 삭제 등 확인이 필요한 폼
    document.addEventListener('submit', function (e) {
        const f = e.target;
        if (f.dataset.confirm && !confirm(f.dataset.confirm)) {
            e.preventDefault();
            return;
        }
        // 전화번호 입력 정규화
        f.querySelectorAll('input[data-phone]').forEach(inp => { inp.value = App.normalizePhone(inp.value); });
        // 중복 제출 방지
        const btn = f.querySelector('button[type=submit], input[type=submit]');
        // (다른 검사에서 제출을 막은 경우에는 버튼을 그대로 둔다)
        if (btn && !f.dataset.allowResubmit) setTimeout(() => { if (!e.defaultPrevented) btn.disabled = true; }, 0);
    }, true);

    // 뒤로가기로 돌아왔을 때 비활성화된 버튼 복구
    window.addEventListener('pageshow', function (e) {
        if (e.persisted) document.querySelectorAll('[type=submit][disabled]').forEach(b => { b.disabled = false; });
    });

    document.addEventListener('DOMContentLoaded', function () {
        // 서버에서 전달한 알림 메시지
        const t = document.body.dataset.toast;
        if (t) App.toast(t, document.body.dataset.toastType);

        // 전화번호 입력칸: 보기 좋게 표시
        document.querySelectorAll('input[data-phone]').forEach(inp => {
            if (inp.value) inp.value = App.phone(inp.value);
            inp.addEventListener('blur', () => { if (inp.value) inp.value = App.phone(App.normalizePhone(inp.value)); });
        });
    });
})();
