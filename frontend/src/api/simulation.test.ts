import { afterEach, describe, expect, it, vi } from 'vitest'
import { getIdToken } from '../auth/auth'
import { ApiError } from './client'
import { getRoadNetwork, runSimulation } from './simulation'

vi.mock('../auth/auth')

const REQUEST = { seed: 15, steps: 2, vehicleCount: 1 }

describe('runSimulation', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('postsTheRequestAsJsonWithTheSignInToken', async () => {
    vi.mocked(getIdToken).mockResolvedValue('token-1')
    const fetchMock = vi.fn().mockResolvedValue({ ok: true, json: () => Promise.resolve({}) })
    vi.stubGlobal('fetch', fetchMock)

    await runSimulation(REQUEST)

    expect(fetchMock.mock.calls[0][0]).toBe('/api/simulations')
    const init = fetchMock.mock.calls[0][1]
    expect(init.method).toBe('POST')
    expect(init.body).toBe('{"seed":15,"steps":2,"vehicleCount":1}')
    expect((init.headers as Headers).get('Authorization')).toBe('Bearer token-1')
    expect((init.headers as Headers).get('Content-Type')).toBe('application/json')
  })

  it('returnsTheResultTheBackendSends', async () => {
    vi.mocked(getIdToken).mockResolvedValue('token-1')
    const result = {
      seed: 15,
      steps: 2,
      vehicleCount: 1,
      vehicles: [{ vehicleId: 1, positions: [{ latitude: 28.6, longitude: 77.2 }] }],
    }
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({ ok: true, json: () => Promise.resolve(result) }))

    await expect(runSimulation(REQUEST)).resolves.toEqual(result)
  })

  it('throwsAnApiErrorWithTheStatusWhenTheBackendRefuses', async () => {
    vi.mocked(getIdToken).mockResolvedValue('token-1')
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({ ok: false, status: 403 }))

    await expect(runSimulation(REQUEST)).rejects.toMatchObject({ status: 403 })
    await expect(runSimulation(REQUEST)).rejects.toBeInstanceOf(ApiError)
  })

  it('throwsWhenTheBackendCannotBeReached', async () => {
    vi.mocked(getIdToken).mockResolvedValue('token-1')
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))

    await expect(runSimulation(REQUEST)).rejects.toThrow('Failed to fetch')
  })
})

describe('getRoadNetwork', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('getsTheRoadsWithTheSignInToken', async () => {
    vi.mocked(getIdToken).mockResolvedValue('token-1')
    const network = { roads: [{ positions: [{ latitude: 28.6, longitude: 77.2 }] }] }
    const fetchMock = vi.fn().mockResolvedValue({ ok: true, json: () => Promise.resolve(network) })
    vi.stubGlobal('fetch', fetchMock)

    await expect(getRoadNetwork()).resolves.toEqual(network)

    expect(fetchMock.mock.calls[0][0]).toBe('/api/road-network')
    expect((fetchMock.mock.calls[0][1].headers as Headers).get('Authorization')).toBe('Bearer token-1')
  })

  it('throwsAnApiErrorWithTheStatusWhenTheMapIsNotAvailable', async () => {
    vi.mocked(getIdToken).mockResolvedValue('token-1')
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({ ok: false, status: 502 }))

    await expect(getRoadNetwork()).rejects.toMatchObject({ status: 502 })
  })
})
