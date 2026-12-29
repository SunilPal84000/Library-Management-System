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
