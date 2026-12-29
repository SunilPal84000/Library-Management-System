// Shared UI Utilities: Mobile Sidebar Toggle, XSS Escaping, Button Loading States, Form Validation & Sorting
const UIHelpers = {
  escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  },

  toggleSidebar() {
    const sidebar = document.querySelector('.sidebar');
    let backdrop = document.getElementById('sidebarBackdrop');
    if (!backdrop) {
      backdrop = document.createElement('div');
      backdrop.id = 'sidebarBackdrop';
      backdrop.className = 'sidebar-backdrop';
      backdrop.onclick = () => UIHelpers.closeSidebar();
      document.body.appendChild(backdrop);
    }
    if (sidebar) {
      sidebar.classList.toggle('show');
      backdrop.classList.toggle('show', sidebar.classList.contains('show'));
    }
  },

  closeSidebar() {
    const sidebar = document.querySelector('.sidebar');
    const backdrop = document.getElementById('sidebarBackdrop');
    if (sidebar) sidebar.classList.remove('show');
    if (backdrop) backdrop.classList.remove('show');
  },

  async withButtonLoading(button, loadingText, asyncFn) {
    if (!button) return asyncFn();
    const originalHtml = button.innerHTML;
    button.disabled = true;
    button.innerHTML = `<span class="spinner-border spinner-border-sm me-1" role="status"></span> ${loadingText || 'Processing...'}`;
    try {
      return await asyncFn();
    } finally {
      button.disabled = false;
      button.innerHTML = originalHtml;
    }
  },

  sortByField(items, field, direction = 'asc') {
    return [...items].sort((a, b) => {
      const av = (a[field] ?? '').toString().toLowerCase();
      const bv = (b[field] ?? '').toString().toLowerCase();
      const an = parseFloat(a[field]);
      const bn = parseFloat(b[field]);
      if (!isNaN(an) && !isNaN(bn) && String(a[field]).match(/^-?\d+(\.\d+)?$/)) {
        return direction === 'asc' ? an - bn : bn - an;
      }
      if (av < bv) return direction === 'asc' ? -1 : 1;
      if (av > bv) return direction === 'asc' ? 1 : -1;
      return 0;
    });
  }
};

// Reusable OTP Recovery Contact & Password Reset Widget (Shared across Admin, Librarian & Student)
window.OtpRecoveryWidget = {
  async mount(containerId, onSaved) {
    const container = document.getElementById(containerId);
    if (!container) return;

    const uid = containerId;
    container.innerHTML = `
      <div class="card card-custom mb-4">
        <div class="card-header d-flex justify-content-between align-items-center flex-wrap gap-2">
          <span><i class="bi bi-shield-check text-primary me-2"></i>Recovery Contact (For OTP Reset)</span>
          <span class="badge bg-secondary" id="otpBadge-${uid}">Checking...</span>
        </div>
        <form class="p-4" id="recForm-${uid}">
          <div class="mb-3">
            <label class="form-label small fw-semibold">Account Login Email</label>
            <input type="text" id="recLoginEmail-${uid}" class="form-control" disabled>
          </div>
          <div class="mb-3">
            <label class="form-label small fw-semibold">Recovery Gmail Address (for Email OTP)</label>
            <input type="email" id="recEmail-${uid}" class="form-control" placeholder="yourname@gmail.com">
            <small class="text-muted">If blank, Email OTP is sent to your Account Login Email.</small>
          </div>
          <div class="mb-3">
            <label class="form-label small fw-semibold">Mobile Number (for SMS OTP)</label>
            <input type="tel" id="recPhone-${uid}" class="form-control" placeholder="+91 9876543210">
          </div>
          <button type="submit" id="recSaveBtn-${uid}" class="btn btn-primary w-100">
            <i class="bi bi-save me-1"></i> Save Recovery Contact
          </button>
        </form>
      </div>

      <div class="card card-custom">
        <div class="card-header">
          <span><i class="bi bi-key text-primary me-2"></i>Change / Reset Password via 6-Digit OTP</span>
        </div>
        <div class="p-4">
          <div class="btn-group w-100 mb-3" role="group">
            <input type="radio" class="btn-check" name="otpCh-${uid}" id="otpChEmail-${uid}" value="EMAIL" checked>
            <label class="btn btn-outline-primary btn-sm" for="otpChEmail-${uid}"><i class="bi bi-envelope me-1"></i> Gmail / Email OTP</label>
            <input type="radio" class="btn-check" name="otpCh-${uid}" id="otpChSms-${uid}" value="SMS">
            <label class="btn btn-outline-primary btn-sm" for="otpChSms-${uid}"><i class="bi bi-phone me-1"></i> Mobile SMS OTP</label>
          </div>
          <button type="button" id="sendOtpBtn-${uid}" class="btn btn-outline-primary w-100 mb-2">
            <i class="bi bi-send me-1"></i> Send 6-Digit OTP
          </button>
          <div id="otpResult-${uid}" class="alert d-none small mb-3"></div>
          <div class="row g-2">
            <div class="col-md-4">
              <label class="form-label small fw-semibold">6-Digit OTP</label>
              <input type="text" id="otpCode-${uid}" class="form-control font-monospace text-center" maxlength="6" placeholder="123456">
            </div>
            <div class="col-md-8">
              <div class="d-flex justify-content-between align-items-center mb-1">
                <label class="form-label small fw-semibold mb-0">New Password (min 6 chars)</label>
                <button type="button" id="genPwBtn-${uid}" class="btn btn-link btn-sm p-0 text-decoration-none">Auto-Generate</button>
              </div>
              <input type="text" id="otpNewPw-${uid}" class="form-control" minlength="6" placeholder="Enter or auto-generate">
            </div>
          </div>
          <button type="button" id="verifyOtpBtn-${uid}" class="btn btn-success w-100 mt-3">
            <i class="bi bi-check2-circle me-1"></i> Verify OTP &amp; Update Password
          </button>
        </div>
      </div>
    `;

    let activeLoginEmail = '';
    let activePhone = '';
    let activeRecEmail = '';

    const loadProfile = async () => {
      try {
        const rec = await API.get('/auth/recovery-profile');
        activeLoginEmail = rec.loginEmail || '';
        activeRecEmail = rec.recoveryEmail || '';
        activePhone = rec.phone || '';
        document.getElementById(`recLoginEmail-${uid}`).value = activeLoginEmail;
        document.getElementById(`recEmail-${uid}`).value = activeRecEmail;
        document.getElementById(`recPhone-${uid}`).value = activePhone;

        const ch = rec.otpChannels || {};
        const badge = document.getElementById(`otpBadge-${uid}`);
        if (ch.emailConfigured && ch.smsConfigured) {
          badge.className = 'badge bg-success';
          badge.textContent = 'Gmail + SMS Live';
        } else if (ch.emailConfigured) {
          badge.className = 'badge bg-success';
          badge.textContent = 'Gmail Live (SMS Unconfigured)';
        } else if (ch.smsConfigured) {
          badge.className = 'badge bg-info text-dark';
          badge.textContent = 'SMS Live (Gmail Unconfigured)';
        } else {
          badge.className = 'badge bg-warning text-dark';
          badge.textContent = ch.devPreviewEnabled ? 'Dev Preview Mode' : 'Not Configured';
        }
      } catch (err) {
        Toast.show('Failed to load recovery settings: ' + err.message, 'danger');
      }
    };

    await loadProfile();

    document.getElementById(`recForm-${uid}`).addEventListener('submit', async (e) => {
      e.preventDefault();
      const btn = document.getElementById(`recSaveBtn-${uid}`);
      const payload = {
        recoveryEmail: document.getElementById(`recEmail-${uid}`).value.trim() || null,
        phone: document.getElementById(`recPhone-${uid}`).value.trim() || null
      };
      await UIHelpers.withButtonLoading(btn, 'Saving...', async () => {
        try {
          await API.put('/auth/recovery-profile', payload);
          Toast.show('Recovery Gmail & Mobile Number saved!', 'success');
          await loadProfile();
          if (typeof onSaved === 'function') onSaved();
        } catch (err) {
          Toast.show(err.message, 'danger');
        }
      });
    });

    document.getElementById(`genPwBtn-${uid}`).addEventListener('click', () => {
      const upper = 'ABCDEFGHJKLMNPQRSTUVWXYZ';
      const lower = 'abcdefghijkmnopqrstuvwxyz';
      const nums = '23456789';
      const syms = '@#$!%*';
      const all = upper + lower + nums + syms;
      const pick = (s) => s[Math.floor(Math.random() * s.length)];
      let pw = pick(upper) + pick(lower) + pick(nums) + pick(syms);
      for (let i = 0; i < 8; i++) pw += pick(all);
      document.getElementById(`otpNewPw-${uid}`).value = pw;
      Toast.show('Strong password generated! Save it before confirming.', 'info');
    });

    document.getElementById(`sendOtpBtn-${uid}`).addEventListener('click', async () => {
      const channel = document.getElementById(`otpChSms-${uid}`).checked ? 'SMS' : 'EMAIL';
      const identifier = channel === 'SMS'
        ? (document.getElementById(`recPhone-${uid}`).value.trim() || activePhone)
        : (document.getElementById(`recEmail-${uid}`).value.trim() || activeRecEmail || activeLoginEmail);
      const alertBox = document.getElementById(`otpResult-${uid}`);

      if (!identifier) {
        Toast.show(channel === 'SMS' ? 'Please save your Mobile Number above first.' : 'Email is required.', 'warning');
        return;
      }

      const btn = document.getElementById(`sendOtpBtn-${uid}`);
      await UIHelpers.withButtonLoading(btn, 'Sending OTP...', async () => {
        try {
          const res = await API.post('/auth/forgot-password-otp', { identifier, channel });
          if (res.deliveryMode === 'DEV_PREVIEW' && res.devOtpPreview) {
            alertBox.className = 'alert alert-warning small mb-3';
            alertBox.innerHTML = `<strong>${UIHelpers.escapeHtml(res.message)}</strong><br>Dev OTP Preview: <span class="badge bg-dark fs-6 font-monospace">${UIHelpers.escapeHtml(res.devOtpPreview)}</span>`;
          } else {
            alertBox.className = 'alert alert-success small mb-3';
            alertBox.textContent = res.message;
          }
          alertBox.classList.remove('d-none');
        } catch (err) {
          alertBox.className = 'alert alert-danger small mb-3';
          alertBox.textContent = err.message;
          alertBox.classList.remove('d-none');
        }
      });
    });

    document.getElementById(`verifyOtpBtn-${uid}`).addEventListener('click', async () => {
      const channel = document.getElementById(`otpChSms-${uid}`).checked ? 'SMS' : 'EMAIL';
      const identifier = channel === 'SMS'
        ? (document.getElementById(`recPhone-${uid}`).value.trim() || activePhone)
        : (document.getElementById(`recEmail-${uid}`).value.trim() || activeRecEmail || activeLoginEmail);
      const otp = document.getElementById(`otpCode-${uid}`).value.trim();
      const newPassword = document.getElementById(`otpNewPw-${uid}`).value;
      const alertBox = document.getElementById(`otpResult-${uid}`);

      if (!/^\d{6}$/.test(otp) || newPassword.length < 6) {
        Toast.show('Valid 6-digit OTP and password (min 6 chars) are required.', 'warning');
        return;
      }

      const btn = document.getElementById(`verifyOtpBtn-${uid}`);
      await UIHelpers.withButtonLoading(btn, 'Verifying...', async () => {
        try {
          const res = await API.post('/auth/reset-password-otp', { identifier, otp, newPassword });
          alertBox.className = 'alert alert-success small mb-3';
          alertBox.textContent = res.message;
          alertBox.classList.remove('d-none');
          Toast.show('Password updated! Please sign in again with your new password.', 'success');
          setTimeout(() => {
            API.clearSession();
            window.location.href = 'login.html';
          }, 1500);
        } catch (err) {
          alertBox.className = 'alert alert-danger small mb-3';
          alertBox.textContent = err.message;
          alertBox.classList.remove('d-none');
        }
      });
    });
  }
};
