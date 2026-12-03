const normalize = (value) => (value ?? '').toLocaleLowerCase('pl');
const dateOrder = (a, b) => a.date.localeCompare(b.date) || a.time.localeCompare(b.time);

export function filterCatalog(events, query, { from, to, category, organizer, availability, sort }) {
  const keywords = normalize(query).trim().split(/\s+/).filter(Boolean);
  const results = events.filter((event) => {
    const text = normalize([event.title, event.description, event.location, event.speaker,
      event.category?.name, event.organizerName].join(' '));
    return (!from || event.date >= from)
      && (!to || event.date <= to)
      && (!category || event.category?.id === category)
      && (!organizer || event.organizerId === organizer)
      && (!availability || (availability === 'available' ? event.availableSeats > 0 : event.availableSeats === 0))
      && keywords.every((word) => text.includes(word));
  });
  const compare = {
    date: dateOrder,
    newest: (a, b) => dateOrder(b, a),
    title: (a, b) => a.title.localeCompare(b.title, 'pl') || dateOrder(a, b),
    seats: (a, b) => b.availableSeats - a.availableSeats || dateOrder(a, b)
  };
  return results.sort(compare[sort] ?? dateOrder);
}
