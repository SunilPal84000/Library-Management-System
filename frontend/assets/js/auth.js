// Auth Guard & Role Router backed by HttpOnly Cookie Session Verification (/api/auth/me)
const AuthGuard = {
  checkAccess(allowedRoles = []) {
    const user = API.getCurrentUser();

    if (!user) {
      window.location.href = 'login.html';
      return false;
    }

    if (allowedRoles.length > 0) {
      const hasPermission = allowedRoles.some(r => user.roles && user.roles.includes(r));
      if (!hasPermission) {
        alert('Access Denied: You do not possess the required privileges for this portal.');
        this.redirectToRoleHome(user);
        return false;
      }
    }

    // Populate user profile info in top bar if present
    const nameEl = document.getElementById('nav-user-name');
    const roleEl = document.getElementById('nav-user-role');
    if (nameEl) nameEl.textContent = user.fullName || user.email;
    if (roleEl) roleEl.textContent = (user.roles || []).join(', ').replace(/ROLE_/g, '');

    // Verify HttpOnly cookie session asynchronously with backend
    API.get('/auth/me').then(me => {
      API.setCurrentUser(me);
      if (allowedRoles.length > 0 && !allowedRoles.some(r => me.roles && me.roles.includes(r))) {
        this.redirectToRoleHome(me);
      }
    }).catch(() => {
      API.clearSession();
      window.location.href = 'login.html';
    });

    return true;
  },

  getDashboardHome() {
    const user = API.getCurrentUser();
    if (!user || !user.roles) return 'login.html';
    if (user.roles.includes('ROLE_ADMIN')) return 'admin-dashboard.html';
    if (user.roles.includes('ROLE_LIBRARIAN')) return 'librarian-dashboard.html';
    if (user.roles.includes('ROLE_STUDENT')) return 'student-dashboard.html';
    return 'login.html';
  },

  redirectToRoleHome(user) {
    if (!user || !user.roles) {
      window.location.href = 'login.html';
      return;
    }
    if (user.roles.includes('ROLE_ADMIN')) {
      window.location.href = 'admin-dashboard.html';
    } else if (user.roles.includes('ROLE_LIBRARIAN')) {
      window.location.href = 'librarian-dashboard.html';
    } else if (user.roles.includes('ROLE_STUDENT')) {
      window.location.href = 'student-dashboard.html';
    } else {
      window.location.href = 'login.html';
    }
  },

  async logout() {
    try {
      await API.post('/auth/logout', {});
    } catch (e) {
      console.warn('Logout call error:', e);
    } finally {
      API.clearSession();
      window.location.href = 'login.html';
    }
  }
};
