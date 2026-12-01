// Auth Guard & Role Router
const AuthGuard = {
  checkAccess(allowedRoles = []) {
    const token = API.getToken();
    const user = API.getCurrentUser();

    if (!token || !user) {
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

  logout() {
    API.clearSession();
    window.location.href = 'login.html';
  }
};
