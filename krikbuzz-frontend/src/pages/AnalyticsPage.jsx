import { useCallback, useEffect, useMemo, useState } from 'react'
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { api, getApiErrorMessage } from '../api/client.js'
import { useApiResource } from '../hooks/useApiResource.js'
import { Card } from '../components/ui/index.jsx'
import { EmptyState, ErrorState, LoadingState, PageHeader, StatCard } from '../components/common/PageComponents.jsx'

export function AnalyticsPage() {
  const [matchId, setMatchId] = useState('')
  const [inningsId, setInningsId] = useState('')
  const matchesRequest = useCallback(async (signal) => {
    const { data } = await api.get('/api/matches', { signal })
    return data
  }, [])
  const { data: matches, loading: matchesLoading, error: matchesError, refresh: refreshMatches } = useApiResource(
    'analytics-matches',
    matchesRequest,
  )

  useEffect(() => {
    if (!matches?.length) {
      setMatchId('')
      return
    }
    if (!matches.some((match) => String(match.id) === matchId)) setMatchId(String(matches[0].id))
  }, [matchId, matches])

  const detailsRequest = useCallback(async (signal) => {
    const [summary, scorecard, overs] = await Promise.all([
      api.get(`/api/matches/${matchId}/summary`, { signal }),
      api.get(`/api/matches/${matchId}/scorecard`, { signal }),
      api.get(`/api/matches/${matchId}/overs`, { signal }),
    ])
    return { summary: summary.data, scorecard: scorecard.data, overs: overs.data }
  }, [matchId])
  const { data, loading, error, refresh } = useApiResource(
    `analytics-${matchId}`,
    detailsRequest,
    { enabled: Boolean(matchId) },
  )

  useEffect(() => {
    const innings = data?.scorecard?.innings || []
    if (!innings.length) {
      setInningsId('')
      return
    }
    if (!innings.some((item) => String(item.score.innings.id) === inningsId)) {
      setInningsId(String(innings[innings.length - 1].score.innings.id))
    }
  }, [data, inningsId])

  const innings = data?.scorecard?.innings || []
  const current = innings.find((item) => String(item.score.innings.id) === inningsId) || innings[innings.length - 1]
  const chartData = useMemo(() => (
    (data?.overs || [])
      .filter((over) => String(over.inningsId) === inningsId)
      .slice()
      .sort((a, b) => a.overNumber - b.overNumber)
      .map((over) => ({
        over: `Over ${over.overNumber}`,
        runs: over.runs,
        wickets: over.wickets,
      }))
  ), [data?.overs, inningsId])

  if (matchesLoading && !matches) return <LoadingState label="Loading matches for analytics…" />
  if (matchesError && !matches) return <ErrorState error={getApiErrorMessage(matchesError)} onRetry={refreshMatches} />
  if (!matches?.length) return <EmptyState title="No match data available" description="Match analytics will appear once fixtures have been added." />

  return (
    <>
      <PageHeader eyebrow="MATCH INSIGHT" title="Match analytics" description="Explore scorecard and over summaries returned by the match service." />
      {matchesError && <ErrorState error={getApiErrorMessage(matchesError)} onRetry={refreshMatches} />}
      <div className="analytics-filters">
        <label>Match
          <select value={matchId} onChange={(event) => { setMatchId(event.target.value); setInningsId('') }}>
            {(matches || []).map((match) => <option key={match.id} value={match.id}>{match.matchName}</option>)}
          </select>
        </label>
        {innings?.length > 0 && (
          <label>Innings
            <select value={inningsId} onChange={(event) => setInningsId(event.target.value)}>
              {innings.map((item) => <option key={item.score.innings.id} value={item.score.innings.id}>{item.score.innings.battingTeamName || `Innings ${item.score.innings.inningsNumber}`}</option>)}
            </select>
          </label>
        )}
      </div>

      {loading && !data && <LoadingState label="Loading scorecard analytics…" />}
      {error && <ErrorState error={getApiErrorMessage(error)} onRetry={refresh} />}
      {data && (
        <>
          <section className="stats-grid analytics-stats">
            <StatCard label="Total runs" value={current?.score.innings.totalRuns ?? '—'} detail={current?.score.innings.battingTeamName || 'Selected innings'} />
            <StatCard label="Wickets" value={current?.score.innings.totalWickets ?? '—'} detail="Recorded in the scorecard" />
            <StatCard label="Overs" value={current?.score.overs ?? '—'} detail={`${current?.score.innings.legalBalls ?? 0} legal deliveries`} />
            <StatCard label="Run rate" value={current?.score.runRate?.toFixed?.(2) ?? '—'} detail="Scorecard value" />
          </section>

          <Card className="analytics-chart-card">
            <div className="section-title-row">
              <div><p className="eyebrow">RUNS SCORED</p><h2>Runs by over</h2></div>
              <span className="muted">{data.summary.result || data.summary.match.status}</span>
            </div>
            {chartData.length
              ? <div className="chart-container">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={chartData} margin={{ top: 8, right: 12, bottom: 4, left: -18 }}>
                    <CartesianGrid stroke="#253446" strokeDasharray="3 3" vertical={false} />
                    <XAxis dataKey="over" stroke="#8291a0" tickLine={false} axisLine={false} />
                    <YAxis allowDecimals={false} stroke="#8291a0" tickLine={false} axisLine={false} />
                    <Tooltip
                      cursor={{ fill: 'rgba(255,255,255,0.035)' }}
                      contentStyle={{ background: '#101c2a', border: '1px solid #29394b', borderRadius: 8, color: '#eaf1f4' }}
                    />
                    <Bar dataKey="runs" name="Runs" fill="#20c99b" radius={[4, 4, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
              : <p className="table-placeholder">Over data is not available for this innings yet.</p>}
          </Card>
        </>
      )}
    </>
  )
}
