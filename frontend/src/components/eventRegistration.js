export function isEventPast(startTime, durationMinutes, now = Date.now()) {
  if (
    typeof startTime !== 'string' ||
    !startTime ||
    !Number.isFinite(durationMinutes) ||
    durationMinutes <= 0
  ) return false;

  const startTimestamp = Date.parse(startTime);
  const endTimestamp = startTimestamp + durationMinutes * 60_000;
  return Number.isFinite(startTimestamp) && endTimestamp <= now;
}