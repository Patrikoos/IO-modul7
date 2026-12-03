import React from 'react';

export const ROLE_LABELS = {
  ADMIN: 'Administrator',
  ORGANIZER: 'Organizator',
  PARTICIPANT: 'Uczestnik'
};

// Odpowiednik StatusBadge z projektu referencyjnego.
export default function RoleBadge({ role }) {
  const known = role in ROLE_LABELS;
  return (
    <span className={known ? `badge badge-role-${role.toLowerCase()}` : 'badge'}>
      {known ? ROLE_LABELS[role] : role || 'Nieznana'}
    </span>
  );
}
