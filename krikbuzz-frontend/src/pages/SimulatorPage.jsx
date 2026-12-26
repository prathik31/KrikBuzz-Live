import { useCallback, useEffect, useState } from 'react'
import { Activity, CircleStop, Play } from 'lucide-react'
import { api, getApiErrorMessage } from '../api/client.js'
import { useApiResource } from '../hooks/useApiResource.js'
import { Badge, Button, Card } from '../components/ui/index.jsx'
import { EmptyState, ErrorState, LoadingState, PageHeader } from '../components/common/PageComponents.jsx'
import { useToast } from '../components/ui/index.jsx'

export function SimulatorPage() {
  const notify = useToast()
  const matchesRequest = useCallback(async (signal) => {
    const { data } = await api.get('/api/matches/live', { signal })
    return data
  }, [])
  const { data: matches, loading: matchesLoading, error: matchesError, refresh: refreshMatches } = useApiResource(
    'simulator-live-matches',
    matchesRequest,
    { pollMs: 15000 },
  )
  const [matchId, setMatchId] = useState('')
  const [intervalSeconds, setIntervalSeconds] = useState(3)
  const [actionError, setActionError] = useState('')
  const [working, setWorking] = useState(false)

  useEffect(() => {
    if (!matches?.length) {
      setMatchId('')
      return
    }
    if (!matches.some((match) => String(match.id) === matchId)) setMatchId(String(matches[0].id))
  }, [matchId, matches])

  const statusRequest = useCallback(async (signal) => {
    const { data } = await api.get(`/api/matches/${matchId}/simulation/status`, { signal })
    return data
  }, [matchId])
  const pollStatus = useCallback((status) => status?.running ? 5000 : 0, [])
  const { data: status, loading: statusLoading, error: statusError, refresh: refreshStatus, updateData } = useApiResource(
    `simulation-status-${matchId}`,
    statusRequest,
    { enabled: Boolean(matchId), pollMs: pollStatus },
  )

  useEffect(() => {
    if (status?.intervalSeconds) setIntervalSeconds(status.intervalSeconds)
  }, [status?.intervalSeconds])

  async function startSimulation() {
    setWorking(true)
    setActionError('')
    try {
      const { data: result } = await api.post(`/api/matches/${matchId}/simulate`, null, {
        params: { intervalSeconds: Number(intervalSeconds) },
      })
      updateData(result)
      notify('Match simulation started.', 'success')
    } catch (error) {
      setActionError(getApiErrorMessage(error, 'Unable to start the match simulator.'))
    } finally {
      setWorking(false)
    }
  }

  async function stopSimulation() {
    setWorking(true)
    setActionError('')
    try {
      const { data: result } = await api.post(`/api/matches/${matchId}/simulation/stop`)
      updateData(result)
      notify('Match simulation stopped.', 'success')
    } catch (error) {
      setActionError(getApiErrorMessage(error, 'Unable to stop the match simulator.'))
    } finally {
      setWorking(false)
    }
  }

  if (matchesLoading && !matches) return <LoadingState label="Loading live matches…" />
  if (matchesError && !matches) return <ErrorState error={getApiErrorMessage(matchesError)} onRetry={refreshMatches} />

  const selectedMatch = (matches || []).find((match) => String(match.id) === matchId)
  return (
    <>
      <PageHeader
        eyebrow="ADMIN WORKSPACE"
        title="Simulator control"
        description="Control the existing automatic delivery simulator for an active match."
      />
      {matchesError && <ErrorState error={getApiErrorMessage(matchesError)} onRetry={refreshMatches} />}
      {!matches?.length
        ? <EmptyState title="No live matches available" description="Start a scheduled match before running its delivery simulator." action={{ to: '/admin/matches', label: 'Manage matches' }} />
        : <section className="simulator-layout">
          <Card className="simulator-control-card">
            <div className="section-title-row"><div><p className="eyebrow">SIMULATOR</p><h2>Automatic deliveries</h2></div><Activity size={18} className="muted-icon" /></div>
            <label className="management-field">Live match
              <select value={matchId} onChange={(event) => { setMatchId(event.target.value); setActionError('') }}>
                {matches.map((match) => <option key={match.id} value={match.id}>{match.matchName}</option>)}
              </select>
            </label>
            <label className="management-field">Delivery interval <span className="optional-label">(seconds)</span>
              <input type="number" min="1" max="3600" required value={intervalSeconds} disabled={status?.running} onChange={(event) => setIntervalSeconds(event.target.value)} />
            </label>
            <p className="field-help">Allowed range: 1–3600 seconds. The simulator uses the existing backend delivery generation and scoring logic.</p>
            {actionError && <p className="form-error" role="alert">{actionError}</p>}
            {statusError && <ErrorState error={getApiErrorMessage(statusError, 'Could not load simulator state.')} onRetry={refreshStatus} />}
            <div className="simulator-actions">
              <Button disabled={working || statusLoading || !matchId || Boolean(status?.running) || !Number.isInteger(Number(intervalSeconds)) || Number(intervalSeconds) < 1 || Number(intervalSeconds) > 3600} onClick={startSimulation}>
                <Play size={15} /> {working ? 'Working…' : 'Start simulation'}
              </Button>
              <Button variant="secondary" disabled={working || statusLoading || !status?.running} onClick={stopSimulation}>
                <CircleStop size={15} /> Stop simulation
              </Button>
            </div>
          </Card>
          <Card className="simulator-status-card">
            <p className="eyebrow">CURRENT STATE</p>
            <div className="simulator-status-line">
              <Badge variant={status?.running ? 'success' : 'neutral'}>{statusLoading ? 'Checking' : status?.running ? 'Running' : 'Stopped'}</Badge>
              {status?.intervalSeconds && <span>One generated delivery every {status.intervalSeconds} seconds</span>}
            </div>
            <h3>{selectedMatch?.matchName}</h3>
            <p className="muted">{selectedMatch?.teamA?.shortName} vs {selectedMatch?.teamB?.shortName}</p>
            <p className="field-help">Delivery updates are broadcast to viewers subscribed to this match’s live scorecard.</p>
          </Card>
        </section>}
    </>
  )
}
