import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { Navigate, useLocation } from 'react-router'
import { ApiError, api } from './api.ts'
import type { Role, User } from './types.ts'

const ME = ['me'] as const

export function useMe() {
  return useQuery({
    queryKey: ME,
    queryFn: async () => {
      try {
        return await api.get<User>('/api/auth/me')
      } catch (e) {
        if (e instanceof ApiError && e.status === 401) return null
        throw e
      }
    },
    staleTime: 5 * 60_000,
  })
}

export interface LoginInput {
  email: string
  password: string
}

export interface RegisterInput extends LoginInput {
  name: string
}

export function useLogin(role: Role) {
  const client = useQueryClient()
  return useMutation({
    mutationFn: async (input: LoginInput) => {
      const user = await api.post<User>('/api/auth/login', input)
      if (user.role !== role) {
        await api.post('/api/auth/logout')
        throw new ApiError(403, 'Wrong app', role === 'EMPLOYEE'
          ? 'This is the kitchen app. Customer accounts order on the customer site.'
          : 'This is the customer site. Kitchen staff sign in on the kitchen app.')
      }
      return user
    },
    onSuccess: (user) => {
      client.clear()
      client.setQueryData(ME, user)
    },
  })
}

export function useRegister() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: (input: RegisterInput) => api.post<User>('/api/auth/register', input),
    onSuccess: (user) => {
      client.clear()
      client.setQueryData(ME, user)
    },
  })
}

export function useLogout() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: () => api.post<void>('/api/auth/logout'),
    onSettled: () => {
      client.clear()
      client.setQueryData(ME, null)
    },
  })
}

export function RequireRole({ role, children }: { role: Role; children: ReactNode }) {
  const me = useMe()
  const location = useLocation()
  if (me.isPending) return <div className="page-loading" aria-busy="true">Loading…</div>
  if (!me.data || me.data.role !== role) {
    return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />
  }
  return <>{children}</>
}
