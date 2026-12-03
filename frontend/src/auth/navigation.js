import { useEffect, useState } from 'react';

// Routing na hashu: bez dodatkowej zależności, a odświeżenie i przycisk Wstecz zachowują widok.
const readRoute = () => window.location.hash.replace(/^#\/?/, '');

export function useHashRoute() {
  const [route, setRoute] = useState(readRoute);
  useEffect(() => {
    const onChange = () => setRoute(readRoute());
    window.addEventListener('hashchange', onChange);
    return () => window.removeEventListener('hashchange', onChange);
  }, []);
  return route;
}

export function navigate(route) {
  window.location.hash = `/${route}`;
}
