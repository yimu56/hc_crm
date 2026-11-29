import { reactive } from 'vue'
import { http } from './api/http'

export const authState = reactive({ nickname: localStorage.getItem('crm_nickname') || '', permissions: [] as string[] })
export async function loadCurrentUser() {
  const user = await http.get<{ nickname: string; permissions: string[] }>('/api/auth/me')
  authState.nickname = user.nickname
  authState.permissions = user.permissions
  localStorage.setItem('crm_nickname', user.nickname)
}
export function logout() {
  http.post('/api/auth/logout').catch(() => undefined).finally(() => {
    localStorage.removeItem('crm_token')
    localStorage.removeItem('crm_nickname')
    location.href = '/login'
  })
}
export function changePassword(oldPassword: string, newPassword: string) {
  return http.post<void>('/api/auth/change-password', { oldPassword, newPassword })
}
