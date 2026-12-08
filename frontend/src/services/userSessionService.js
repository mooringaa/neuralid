import { post } from './apiClient';

// Katılımcı kimliği giriş cookie'sinden gelir (authService); istek gövdesinde gönderilmez.

// Backend'de yeni oturum açar, sessionID döner
export async function startTask(taskId) {
  const { sessionID } = await post('/api/v1/sessions/start', { taskID: taskId });
  return sessionID;
}

// Cevabı gönderir ve oturumu kapatır (doğru/yanlış bilgisi dönmez)
export async function submitAnswer(sessionId, finalAnswer) {
  await post('/api/v1/sessions/submit', { sessionID: sessionId, finalAnswer });
}

// Gönderilmemiş oturumu bırakır (STARTED -> ABANDONED). Zaten gönderilmişse backend 409 döner.
export async function abandonTask(sessionId) {
  await post(`/api/v1/sessions/${sessionId}/abandon`);
}
