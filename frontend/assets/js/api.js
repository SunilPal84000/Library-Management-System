// Centralized API Client with JWT Bearer Token Injection and Interception
const API_HOST = window.localStorage.getItem('api_host')
  || (window.location.port === '8080' ? '' : 'http://localhost:8080');

const API = {
  baseUrl: `${API_HOST}/api`,

  getToken() {
    return localStorage.getItem('jwt_token');
  },

  setToken(token) {
    localStorage.setItem('jwt_token', token);
  },

  getCurrentUser() {
    const raw = localStorage.getItem('user_data');
    return raw ? JSON.parse(raw) : null;
  },

  setCurrentUser(data) {
    localStorage.setItem('user_data', JSON.stringify(data));
  },

  clearSession() {
    localStorage.removeItem('jwt_token');
    localStorage.removeItem('user_data');
  },

  async request(endpoint, options = {}) {
    const headers = options.headers || {};
    const token = this.getToken();

    if (token) {
      headers['Authorization'] = `Bearer ${token}`;
    }

    if (!(options.body instanceof FormData) && !headers['Content-Type']) {
      headers['Content-Type'] = 'application/json';
    }

    const config = {
      ...options,
      headers
    };

    try {
      const response = await fetch(`${this.baseUrl}${endpoint}`, config);

      if (response.status === 401) {
        this.clearSession();
        const path = window.location.pathname;
        if (!path.endsWith('login.html') && !path.endsWith('register.html') && !path.endsWith('index.html') && path !== '/') {
          window.location.href = 'login.html';
        }
        throw new Error('Authentication expired. Please log in again.');
      }

      if (response.status === 204) {
        return null;
      }

      const contentType = response.headers.get('content-type');
      if (contentType && contentType.includes('application/pdf')) {
        if (!response.ok) {
          throw new Error('Failed to generate PDF receipt.');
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
    toast.innerHTML = `
      <div class="d-flex">
        <div class="toast-body fw-medium">${message}</div>
        <button type="button" class="btn-close me-2 m-auto" data-bs-dismiss="toast"></button>
      </div>
    `;

    container.appendChild(toast);
    setTimeout(() => {
      toast.classList.remove('show');
      toast.remove();
    }, 4500);
  }
};
