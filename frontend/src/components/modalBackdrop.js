export function shouldCloseOnBackdropClick(event, startedOnBackdrop, endedOnBackdrop) {
  return startedOnBackdrop && endedOnBackdrop && event.target === event.currentTarget;
}