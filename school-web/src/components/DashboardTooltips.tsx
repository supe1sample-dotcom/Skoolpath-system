import { useEffect, useId } from 'react';

// One delegated tooltip for existing title attributes, including controls in portals.
export function DashboardTooltips() {
  const id = useId();
  useEffect(() => {
    const box = document.createElement('div');
    box.id = id;
    box.className = 'dashboard-tooltip';
    box.setAttribute('role', 'tooltip');
    let anchor: HTMLElement | null = null;
    let label = '';
    let timer = 0;
    const observer = new MutationObserver(() => {
      if (!anchor?.isConnected || anchor.title !== '') hide();
    });

    function hide() {
      if (!anchor) return;
      clearTimeout(timer);
      observer.disconnect();
      if (anchor.getAttribute('title') === '') anchor.title = label;
      const others = anchor.getAttribute('aria-describedby')?.split(' ').filter(token => token !== id);
      if (others?.length) anchor.setAttribute('aria-describedby', others.join(' '));
      else anchor.removeAttribute('aria-describedby');
      box.remove();
      anchor = null;
    }

    function position() {
      if (!anchor?.isConnected) return hide();
      const r = anchor.getBoundingClientRect();
      box.textContent = label;
      (document.fullscreenElement || document.body).append(box);
      const { width, height } = box.getBoundingClientRect();
      const x = r.left + (r.width - width) / 2;
      const y = r.top >= height + 16 ? r.top - height - 8 : r.bottom + 8;
      box.style.left = Math.max(8, Math.min(x, innerWidth - width - 8)) + 'px';
      box.style.top = Math.max(8, Math.min(y, innerHeight - height - 8)) + 'px';
      const described = anchor.getAttribute('aria-describedby');
      anchor.setAttribute('aria-describedby', described ? described + ' ' + id : id);
      observer.observe(document.body, {childList:true, subtree:true});
      observer.observe(anchor, {attributes:true, attributeFilter:['title']});
    }

    function show(event: Event) {
      if (event instanceof PointerEvent && event.pointerType === 'touch') return;
      const target = event.target instanceof Element ? event.target.closest('[title]') : null;
      if (target === anchor) return;
      hide();
      if (!(target instanceof HTMLElement) || !target.title) return;
      anchor = target;
      label = target.title;
      // Suppress the browser's duplicate until the user leaves this control.
      target.title = '';
      if (event.type === 'focusin') position();
      else timer = window.setTimeout(position, 320);
    }

    function leave(event: MouseEvent | FocusEvent) {
      if (anchor && !(event.relatedTarget instanceof Node && anchor.contains(event.relatedTarget))) hide();
    }

    const controller = new AbortController();
    const options = { signal: controller.signal, capture: true };
    document.addEventListener('pointerover', show, options);
    document.addEventListener('pointerout', leave, options);
    document.addEventListener('focusin', show, options);
    document.addEventListener('focusout', leave, options);
    document.addEventListener('pointerdown', hide, options);
    document.addEventListener('keydown', e => { if (e.key === 'Escape') hide(); }, options);
    window.addEventListener('scroll', hide, options);
    window.addEventListener('resize', hide, options);
    window.addEventListener('blur', hide, options);
    return () => { controller.abort(); hide(); };
  }, [id]);
  return null;
}
