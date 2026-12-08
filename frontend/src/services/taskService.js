import { get } from './apiClient';

// Katılımcının bir turu, backend'in belirlediği sırayla: TYPING, LOGIC, MATH, PUZZLE, MOUSE.
// Katılımcı giriş cookie'sinden.
export async function getNextTasks() {
  return get('/api/v1/tasks/next');
}

// Onay ekranındaki katılımcı kodu girişi görevi (CODE_ENTRY)
export async function getCodeEntryTask() {
  return get('/api/v1/tasks/code-entry');
}
