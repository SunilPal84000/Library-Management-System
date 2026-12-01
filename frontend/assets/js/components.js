// Shared UI Component Loader & Utilities
const UIComponents = {
  async loadInto(elementId, componentPath) {
    const host = document.getElementById(elementId);
    if (!host) return;
    try {
      const res = await fetch(componentPath);
      if (res.ok) {
        host.innerHTML = await res.text();
        this.highlightActiveLinks(host);
      }
    } catch (err) {
      console.warn(`Could not load component ${componentPath}:`, err);
    }
  },

  highlightActiveLinks(container = document) {
    const currentFile = window.location.pathname.split('/').pop() || 'index.html';
    container.querySelectorAll('a.nav-link').forEach(link => {
      const href = link.getAttribute('href');
      if (href === currentFile) {
        link.classList.add('active');
      } else {
        link.classList.remove('active');
      }
    });
  }
};
