function getTomorrowDate() {
  const date = new Date();
  date.setDate(date.getDate() + 1);
  return date.toISOString().split('T')[0];
}

export function createNewEventForm(categories = []) {
  return {
    title: '',
    description: '',
    date: getTomorrowDate(),
    time: '12:00',
    durationMinutes: 60,
    location: '',
    speaker: '',
    capacity: 50,
    categoryId: categories[0]?.id || '',
    publishImmediately: true
  };
}