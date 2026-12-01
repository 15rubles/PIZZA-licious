import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { api, ApiError, errorMessage } from './api.ts'

function json(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })
}

function clearCookies() {
  for (const c of document.cookie.split('; ')) {
    if (c) document.cookie = c.split('=')[0] + '=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/'
  }
}

describe('api client', () => {
  const fetchMock = vi.fn<typeof fetch>()

  beforeEach(() => {
    clearCookies()
    fetchMock.mockReset()
    vi.stubGlobal('fetch', fetchMock)
  })
  afterEach(() => vi.unstubAllGlobals())

  it('sends the XSRF-TOKEN cookie back as the X-XSRF-TOKEN header on writes', async () => {
    document.cookie = 'XSRF-TOKEN=abc123; path=/'
    fetchMock.mockResolvedValueOnce(json(200, { id: 1 }))

    await api.post('/api/orders')

    const init = fetchMock.mock.calls[0][1]!
    expect((init.headers as Record<string, string>)['X-XSRF-TOKEN']).toBe('abc123')
  })

  it('does not send the CSRF header on reads', async () => {
    document.cookie = 'XSRF-TOKEN=abc123; path=/'
    fetchMock.mockResolvedValueOnce(json(200, []))

    await api.get('/api/orders/mine')

    expect((fetchMock.mock.calls[0][1]!.headers as Record<string, string>)['X-XSRF-TOKEN']).toBeUndefined()
  })

  it('fetches a CSRF token first when there is none', async () => {
    fetchMock
      .mockImplementationOnce(async () => {
        document.cookie = 'XSRF-TOKEN=fresh; path=/'
        return new Response(null, { status: 204 })
      })
      .mockResolvedValueOnce(json(200, { ok: true }))

    await api.post('/api/orders')

    expect(fetchMock.mock.calls[0][0]).toBe('/api/auth/csrf')
    expect((fetchMock.mock.calls[1][1]!.headers as Record<string, string>)['X-XSRF-TOKEN']).toBe('fresh')
  })

  it('retries a write once with a fresh token after a 403', async () => {
    document.cookie = 'XSRF-TOKEN=stale; path=/'
    fetchMock
      .mockResolvedValueOnce(new Response(null, { status: 403 }))
      .mockImplementationOnce(async () => {
        document.cookie = 'XSRF-TOKEN=new; path=/'
        return new Response(null, { status: 204 })
      })
      .mockResolvedValueOnce(json(200, { ok: true }))

    await expect(api.post('/api/orders')).resolves.toEqual({ ok: true })
    expect(fetchMock).toHaveBeenCalledTimes(3)
  })

  it('turns problem details into an ApiError', async () => {
    document.cookie = 'XSRF-TOKEN=t; path=/'
    fetchMock.mockResolvedValueOnce(json(409, {
      title: 'Order changed by someone else',
      detail: 'This order was updated while you were looking at it. Refresh and try again.',
      status: 409,
    }))

    const error = await api.patch('/api/kitchen/orders/1/status', {}).catch((e: unknown) => e)

    expect(error).toBeInstanceOf(ApiError)
    expect((error as ApiError).status).toBe(409)
    expect(errorMessage(error)).toContain('Refresh and try again')
  })

  it('keeps field errors from validation failures', async () => {
    fetchMock.mockResolvedValueOnce(json(400, { title: 'Validation failed', detail: 'Some fields are invalid', errors: { email: 'must be a well-formed email address' } }))

    const error = (await api.get('/api/x').catch((e: unknown) => e)) as ApiError

    expect(error.fieldErrors.email).toBe('must be a well-formed email address')
  })

  it('returns undefined for 204 No Content', async () => {
    document.cookie = 'XSRF-TOKEN=t; path=/'
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }))

    await expect(api.del('/api/orders/1')).resolves.toBeUndefined()
  })
})
