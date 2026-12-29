// Centralized API Client using HttpOnly Cookie JWT Authentication + Double-Submit CSRF Protection
const isLocalStaticDevPort = (window.location.hostname === 'localhost' || window.location.hostname === '127.0.0.1')
  && window.location.port
  && !['80', '443', '8080'].includes(window.location.port);
const API_HOST = window.API_HOST
  || window.localStorage.getItem('api_host')
  || (isLocalStaticDevPort ? 'http://localhost:8080' : '');

const API = {
  baseUrl: `${API_HOST}/api`,

  getCookie(name) {
    const match = document.cookie.match(new RegExp('(?:^|; )' + name.replace(/([.$?*|{}()[\]\\/+^])/g, '\\$1') + '=([^;]*)'));
    return match ? decodeURIComponent(match[1]) : null;
  },

  async ensureCsrfToken() {
    let token = this.getCookie('XSRF-TOKEN');
    if (!token) {
      try {
        const res = await fetch(`${this.baseUrl}/auth/csrf`, {
          method: 'GET',
          credentials: 'include'
        });
        if (res.ok) {
          const body = await res.json();
          token = this.getCookie('XSRF-TOKEN') || body.token;
        }
      } catch (e) {
        console.warn('CSRF initialization warning:', e);
      }
    }
    return token;
  },

  // Only non-sensitive display metadata (name, roles, student code) is cached in localStorage;
  // JWT authentication credential is stored strictly in an HttpOnly cookie by the backend.
  getCurrentUser() {
    const raw = localStorage.getItem('user_data');
    return raw ? JSON.parse(raw) : null;
  },

  setCurrentUser(data) {
    const safeProfile = {
      email: data.email,
      fullName: data.fullName,
      roles: data.roles,
      userId: data.userId,
      profileId: data.profileId,
      code: data.code
    };
    localStorage.setItem('user_data', JSON.stringify(safeProfile));
  },

  clearSession() {
    localStorage.removeItem('user_data');
    localStorage.removeItem('jwt_token'); // clean up any legacy token key
  },

  async request(endpoint, options = {}) {
    const method = (options.method || 'GET').toUpperCase();
    const headers = options.headers || {};

    if (!(options.body instanceof FormData) && !headers['Content-Type']) {
      headers['Content-Type'] = 'application/json';
    }

    // Attach CSRF header for state-changing methods
    if (!['GET', 'HEAD', 'OPTIONS', 'TRACE'].includes(method)) {
      const xsrf = await this.ensureCsrfToken();
      if (xsrf) {
        headers['X-XSRF-TOKEN'] = xsrf;
      }
    }

    const config = {
      ...options,
      method,
      headers,
      credentials: 'include' // Always send HttpOnly JWT cookie & CSRF cookie
    };

    try {
      const response = await fetch(`${this.baseUrl}${endpoint}`, config);

      if (response.status === 401) {
        this.clearSession();
        const path = window.location.pathname;
        if (!path.endsWith('login.html') && !path.endsWith('register.html') && !path.endsWith('index.html') && path !== '/') {
          window.location.href = 'login.html';
        }
        throw new Error('Authentication required or session expired. Please log in.');
      }

      if (response.status === 204) {
        return null;
      }

      const contentType = response.headers.get('content-type');
      if (contentType && contentType.includes('application/pdf')) {
        if (!response.ok) {
          throw new Error('Failed to generate PDF document.');
        }
        return await response.blob();
      }

      const data = await response.json();

      if (!response.ok) {
        const errorMsg = data.validationErrors
          ? Object.values(data.validationErrors).join('; ')
          : (data.message || 'An error occurred while processing the request.');
        throw new Error(errorMsg);
      }

      return data;
    } catch (err) {
      console.error(`API Error [${endpoint}]:`, err);
      throw err;
    }
  },

  get(endpoint) {
    return this.request(endpoint, { method: 'GET' });
  },

  post(endpoint, body) {
    return this.request(endpoint, {
      method: 'POST',
      body: body instanceof FormData ? body : JSON.stringify(body)
    });
  },

  put(endpoint, body) {
    return this.request(endpoint, {
      method: 'PUT',
      body: body instanceof FormData ? body : JSON.stringify(body)
    });
  },

  patch(endpoint, body) {
    return this.request(endpoint, {
      method: 'PATCH',
      body: body ? JSON.stringify(body) : undefined
    });
  },

  delete(endpoint) {
    return this.request(endpoint, { method: 'DELETE' });
  },

  async download(endpoint, filename) {
    const blob = await this.get(endpoint);
    const url = window.URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = filename || 'document.pdf';
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    window.URL.revokeObjectURL(url);
  }
};

// UI Notification Helper (Toast / Alerts)
const Toast = {
  show(message, type = 'success') {
    let container = document.getElementById('toast-container');
    if (!container) {
      container = document.createElement('div');
      container.id = 'toast-container';
      container.style.cssText = 'position:fixed;top:20px;right:20px;z-index:9999;display:flex;flex-direction:column;gap:10px;';
      document.body.appendChild(container);
    }

    const normalized = type === 'error' ? 'danger' : type;
    const toast = document.createElement('div');
    const bgClass = normalized === 'success'
      ? 'bg-success text-white'
      : (normalized === 'danger' ? 'bg-danger text-white' : (normalized === 'info' ? 'bg-info text-dark' : 'bg-warning text-dark'));
    toast.className = `toast align-items-center ${bgClass} border-0 show`;
    toast.setAttribute('role', 'alert');
    const wrapper = document.createElement('div');
    wrapper.className = 'd-flex';
    const bodyEl = document.createElement('div');
    bodyEl.className = 'toast-body fw-medium';
    bodyEl.textContent = message != null ? String(message) : '';
    const closeBtn = document.createElement('button');
    closeBtn.type = 'button';
    closeBtn.className = 'btn-close me-2 m-auto';
    closeBtn.setAttribute('data-bs-dismiss', 'toast');
    wrapper.appendChild(bodyEl);
    wrapper.appendChild(closeBtn);
    toast.appendChild(wrapper);

    container.appendChild(toast);
    setTimeout(() => {
      toast.classList.remove('show');
      toast.remove();
    }, 4500);
  }
};
