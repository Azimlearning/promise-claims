/** Keeps Tab and Shift+Tab inside a dialog. */
export function loopFocus(event: KeyboardEvent, within: HTMLElement): void {
  const items = [...within.querySelectorAll<HTMLElement>('button:not([disabled]), [href]')];
  const first = items[0];
  const last = items[items.length - 1];
  if (!first || !last) {
    return;
  }
  const active = within.ownerDocument.activeElement;
  if (event.shiftKey && (active === first || active === within)) {
    event.preventDefault();
    last.focus();
  } else if (!event.shiftKey && active === last) {
    event.preventDefault();
    first.focus();
  }
}
