import React, { useEffect, useId, useRef, useState } from 'react';
import { shouldCloseOnBackdropClick } from './modalBackdrop.js';

const FOCUSABLE =
  'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled])';

// Okno w układzie EventFormModal / EventDetailsModal z projektu referencyjnego.
export default function Modal({ title, onClose, children }) {
  const titleId = useId();
  const dialogRef = useRef(null);
  const pointerStartedOnBackdrop = useRef(false);
  const pointerEndedOnBackdrop = useRef(false);

  const handleBackdropClick = (e) => {
    if (shouldCloseOnBackdropClick(e, pointerStartedOnBackdrop.current, pointerEndedOnBackdrop.current)) onClose();
    pointerStartedOnBackdrop.current = false;
    pointerEndedOnBackdrop.current = false;
  };

  // Fokus trafia do pierwszego pola okna, a po zamknięciu wraca do elementu, który je
  // otworzył. Ustawiany w efekcie (nie autoFocus), bo StrictMode ponawia efekty.
  const [opener] = useState(() => document.activeElement);
  useEffect(() => {
    dialogRef.current.querySelector('input, select, textarea')?.focus();
    return () => opener?.focus?.();
  }, [opener]);

  useEffect(() => {
    const onKeyDown = (e) => {
      if (e.key === 'Escape') {
        onClose();
        return;
      }
      if (e.key !== 'Tab') return;
      // Tab i Shift+Tab krążą wewnątrz okna.
      const focusable = dialogRef.current.querySelectorAll(FOCUSABLE);
      const first = focusable[0];
      const last = focusable[focusable.length - 1];
      if (!dialogRef.current.contains(document.activeElement)) {
        e.preventDefault();
        first.focus();
      } else if (e.shiftKey && document.activeElement === first) {
        e.preventDefault();
        last.focus();
      } else if (!e.shiftKey && document.activeElement === last) {
        e.preventDefault();
        first.focus();
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [onClose]);

  return (
    <div
      className="modal-backdrop"
      onPointerDown={(e) => { pointerStartedOnBackdrop.current = e.target === e.currentTarget; }}
      onPointerUp={(e) => { pointerEndedOnBackdrop.current = e.target === e.currentTarget; }}
      onClick={handleBackdropClick}
    >
      <div
        ref={dialogRef}
        className="modal modal-narrow"
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="modal-header">
          <h2 id={titleId}>{title}</h2>
          <button type="button" className="btn-icon" onClick={onClose} aria-label="Zamknij">
            ✕
          </button>
        </div>
        {children}
      </div>
    </div>
  );
}
