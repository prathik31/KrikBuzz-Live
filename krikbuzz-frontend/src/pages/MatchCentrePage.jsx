import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Client } from '@stomp/stompjs'
import { Activity, ArrowLeft, Radio } from 'lucide-react'
import { Link, useParams } from 'react-router-dom'
import { api, getApiErrorMessage } from '../api/client.js'
import { useAuth } from '../auth/AuthContext.jsx'
import { useApiResource } from '../hooks/useApiResource.js'
import { Badge, Card, DataTable } from '../components/ui/index.jsx'
import { EmptyState, ErrorState, LoadingState, PageHeader } from '../components/common/PageComponents.jsx'
import { useToast } from '../components/ui/index.jsx'
import { MatchToolsPage } from './MatchToolsPage.jsx'

const WS_URL = import.meta.env.VITE_WS_URL
  || `${window.location.protocol === 'https:' ? 'wss:' : 'ws:'}//${window.location.host}/ws-stomp`

function formatOvers(legalBalls = 0) {
  return `${Math.floor(legalBalls / 6)}.${legalBalls % 6}`
}

function updateScorecardForEvent(scorecard, event) {
  const found = scorecard.innings.some((item) => item.score.innings.id === event.inningsId)
  const innings = scorecard.innings.map((item) => {
    if (item.score.innings.id !== event.inningsId) return item
    return {
      ...item,
      score: {
        ...item.score,
        innings: {
          ...item.score.innings,
          totalRuns: event.currentScore,
          totalWickets: event.wickets,
          legalBalls: event.legalBalls,
          extras: event.extras,
          status: event.inningsStatus,
        },
        overs: formatOvers(event.legalBalls),
        runRate: event.legalBalls === 0 ? 0 : Math.round((event.currentScore * 6 / event.legalBalls) * 100) / 100,
      },
    }
  })

  if (!found) {
    innings.push({
      score: {
        innings: {
          id: event.inningsId,
          matchId: event.matchId,
          inningsNumber: event.inningsNumber,
          battingTeamId: null,
          battingTeamName: event.battingTeamName,
          bowlingTeamId: null,
          bowlingTeamName: null,
          totalRuns: event.currentScore,
          totalWickets: event.wickets,
          legalBalls: event.legalBalls,
          extras: event.extras,
          status: event.inningsStatus,
          startedAt: null,
          completedAt: null,
        },
        overs: formatOvers(event.legalBalls),
        runRate: event.legalBalls === 0 ? 0 : Math.round((event.currentScore * 6 / event.legalBalls) * 100) / 100,
        target: null,
      },
      batting: [],
      bowling: [],
    })
  }
  return { ...scorecard, innings }
}

function updateOversForEvent(overs, event) {
  const delivery = event.delivery
  if (!delivery) return overs
  const wickets = delivery.wicketType && delivery.wicketType !== 'NONE' ? 1 : 0
  const foundOver = overs.find((item) => (
    item.inningsId === event.inningsId && item.overNumber === event.overNumber
  ))
  if (!foundOver) {
    return [...overs, {
      inningsId: event.inningsId,
      overNumber: event.overNumber,
      runs: delivery.totalRuns || 0,
      wickets,
      legalBalls: delivery.legalDelivery ? 1 : 0,
      balls: [delivery],
    }]
  }
  if (foundOver.balls.some((ball) => ball.sequenceNumber === delivery.sequenceNumber)) return overs
  return overs.map((item) => {
    if (item !== foundOver) return item
    return {
      ...item,
      runs: item.runs + (delivery.totalRuns || 0),
      wickets: item.wickets + wickets,
      legalBalls: item.legalBalls + (delivery.legalDelivery ? 1 : 0),
      balls: [...item.balls, delivery],
    }
  })
}

function hasWicket(ball) {
  const wicketType = ball.wicketType ?? ball.event?.delivery?.wicketType
  return Boolean(wicketType && wicketType !== 'NONE')
}

function displayBall(ball) {
  if (hasWicket(ball)) return 'W'
  const runs = ball.totalRuns ?? ball.event?.runs ?? 0
  if (ball.extraType === 'WIDE') return runs > 1 ? `${runs}Wd` : 'Wd'
  if (ball.extraType === 'NO_BALL') return runs > 1 ? `${runs}Nb` : 'Nb'
  return runs === 0 ? '·' : String(runs)
}

function getRecentBalls(overs) {
  return overs.flatMap((over) => over.balls.map((ball) => ({
    ...ball,
    inningsId: over.inningsId,
  }))).sort((a, b) => {
    const timeDelta = new Date(b.createdAt || 0).getTime() - new Date(a.createdAt || 0).getTime()
    if (Number.isFinite(timeDelta) && timeDelta !== 0) return timeDelta
    return (b.sequenceNumber || 0) - (a.sequenceNumber || 0)
  }).slice(0, 8)
}

function eventAsBall(event) {
  return {
    ...event.delivery,
    inningsId: event.inningsId,
    sequenceNumber: event.sequenceNumber,
    overNumber: event.overNumber,
    ballNumber: event.ballNumber,
    event,
  }
}

export function MatchCentrePage({ matchId: publicMatchId }) {
  const { matchId: routeMatchId } = useParams()
  const matchId = publicMatchId || routeMatchId
  const isDemo = matchId === 'demo'
  const id = isDemo ? 'demo' : Number(matchId)
  const { token, user } = useAuth()
  const notify = useToast()
  const [connection, setConnection] = useState('Connecting')
  const [liveEvents, setLiveEvents] = useState([])
  const [activeTab, setActiveTab] = useState('Overview')
  const latestSequenceByInnings = useRef(new Map())
  const stompClientRef = useRef(null)

  const request = useCallback(async (signal) => {
    const [scorecardResponse, oversResponse] = await Promise.all([
      api.get(`/api/matches/${id}/scorecard`, { signal }),
      api.get(`/api/matches/${id}/overs`, { signal }),
    ])
    return { scorecard: scorecardResponse.data, overs: oversResponse.data }
  }, [id])
  const pollInterval = useCallback((snapshot) => (
    !snapshot?.scorecard?.match || snapshot.scorecard.match.status === 'LIVE' ? 12000 : 0
  ), [])
  const { data, loading, error, refresh, updateData } = useApiResource(
    `match-centre-${id}`,
    request,
    { pollMs: pollInterval },
  )

  const isLive = data?.scorecard?.match?.status === 'LIVE'
  const resolvedMatchId = data?.scorecard?.match?.id || (isDemo ? null : id)
  const tabs = ['Overview', 'Scorecard', 'Commentary', 'Overs', 'Leaderboard']
  if (user?.role === 'FAN') tabs.push('Predictions', 'Chat')
  if (user?.role === 'FAN' || user?.role === 'ADMIN') tabs.push('Ask the Match')

  useEffect(() => {
    if (!data) return
    for (const over of data.overs) {
      const current = latestSequenceByInnings.current.get(over.inningsId) || 0
      const latest = over.balls.reduce((sequence, ball) => Math.max(sequence, ball.sequenceNumber || 0), current)
      latestSequenceByInnings.current.set(over.inningsId, latest)
    }
  }, [data])

  useEffect(() => {
    if (!isLive || !token || !Number.isSafeInteger(resolvedMatchId) || resolvedMatchId < 1) {
      setConnection('Disconnected')
      return undefined
    }

    let active = true
    const client = new Client({
      brokerURL: WS_URL,
      connectHeaders: { Authorization: `Bearer ${token}` },
      reconnectDelay: 5000,
      onConnect: () => {
        if (!active) return
        setConnection('Connected')
        client.subscribe(`/topic/matches/${resolvedMatchId}`, (message) => {
          if (!active) return
          let event
          try {
            event = JSON.parse(message.body)
          } catch {
            notify('A live match update could not be read.', 'error')
            return
          }
          if (Number(event.matchId) !== resolvedMatchId || !event.inningsId || !event.sequenceNumber) {
            notify('A live match update did not match this scorecard.', 'error')
            return
          }
          const sequence = Number(event.sequenceNumber)
          const previous = latestSequenceByInnings.current.get(event.inningsId) || 0
          if (!Number.isSafeInteger(sequence) || sequence <= previous) return
          latestSequenceByInnings.current.set(event.inningsId, sequence)
          setLiveEvents((current) => [event, ...current].slice(0, 8))
          updateData((current) => {
            if (!current) return current
            return {
              scorecard: updateScorecardForEvent(current.scorecard, event),
              overs: updateOversForEvent(current.overs, event),
            }
          })
        })
        refresh()
      },
      onWebSocketClose: () => {
        if (active) setConnection('Reconnecting')
      },
      onStompError: (frame) => {
        if (!active) return
        setConnection('Disconnected')
        notify(frame.headers.message || 'The live score connection reported an error.', 'error')
      },
    })

    stompClientRef.current = client
    client.activate()
    return () => {
      active = false
      if (stompClientRef.current === client) stompClientRef.current = null
      void client.deactivate()
    }
  }, [resolvedMatchId, isLive, notify, refresh, token, updateData])

  const scorecard = data?.scorecard
  const innings = scorecard?.innings || []
  const currentInnings = innings.slice().reverse().find((item) => item.score.innings.status === 'IN_PROGRESS')
    || innings[innings.length - 1]
  const recentBalls = useMemo(() => {
    const fromApi = getRecentBalls(data?.overs || [])
    const merged = [...liveEvents.map(eventAsBall), ...fromApi]
    const unique = new Map()
    for (const ball of merged) {
      const key = `${ball.inningsId}:${ball.sequenceNumber}`
      if (!unique.has(key)) unique.set(key, ball)
    }
    return [...unique.values()].sort((a, b) => {
      const aTime = new Date(a.event?.delivery?.createdAt || a.createdAt || 0).getTime()
      const bTime = new Date(b.event?.delivery?.createdAt || b.createdAt || 0).getTime()
      if (Number.isFinite(aTime) && Number.isFinite(bTime) && aTime !== bTime) return bTime - aTime
      return (b.sequenceNumber || 0) - (a.sequenceNumber || 0)
    }).slice(0, 8)
  }, [data?.overs, liveEvents])
  const newestBall = recentBalls[0]
  const newestEvent = newestBall?.event
  const currentRun = newestEvent && newestEvent.inningsId === currentInnings?.score.innings.id
    ? newestEvent.currentScore
    : currentInnings?.score.innings.totalRuns
  const currentWickets = newestEvent && newestEvent.inningsId === currentInnings?.score.innings.id
    ? newestEvent.wickets
    : currentInnings?.score.innings.totalWickets
  const currentOvers = newestEvent && newestEvent.inningsId === currentInnings?.score.innings.id
    ? formatOvers(newestEvent.legalBalls)
    : currentInnings?.score.overs || '0.0'
  const runRate = newestEvent && newestEvent.inningsId === currentInnings?.score.innings.id
    ? newestEvent.legalBalls === 0 ? '0.00' : (newestEvent.currentScore * 6 / newestEvent.legalBalls).toFixed(2)
    : currentInnings?.score.runRate?.toFixed?.(2) || '0.00'

  if (!isDemo && (!Number.isSafeInteger(id) || id < 1)) {
    return <EmptyState title="Invalid match" description="This match link does not contain a valid match ID." action={{ to: '/matches/live', label: 'Browse matches' }} />
  }
  if (loading && !data) return <LoadingState label="Loading match centre…" />
  if (error && !data) return <ErrorState error={getApiErrorMessage(error, 'Unable to load this match.')} onRetry={refresh} />
  if (!scorecard) return <EmptyState title="Match unavailable" description="The match scorecard could not be found." action={{ to: '/matches/live', label: 'Browse matches' }} />

  const battingRows = currentInnings?.batting || []
  const bowlingRows = currentInnings?.bowling || []
  const inningsId = currentInnings?.score?.innings?.id
  const currentOversData = (data?.overs || [])
    .filter((over) => over.inningsId === inningsId)
    .slice()
    .sort((a, b) => b.overNumber - a.overNumber)

  return (
    <>
      <PageHeader
        eyebrow={scorecard.match.matchType || 'MATCH CENTRE'}
        title={scorecard.match.matchName}
        description={[scorecard.match.venue, scorecard.match.totalOvers && `${scorecard.match.totalOvers} overs`].filter(Boolean).join(' · ')}
        actions={<Link className="back-link" to="/matches/live"><ArrowLeft size={15} /> All live matches</Link>}
      />
      {error && <ErrorState error={getApiErrorMessage(error, 'Live data may be out of date.')} onRetry={refresh} />}
      <nav className="match-centre-tabs" aria-label="Match centre sections">
        {tabs.map((tab) => (
          <button
            type="button"
            key={tab}
            className={activeTab === tab ? 'is-active' : ''}
            aria-current={activeTab === tab ? 'page' : undefined}
            onClick={() => setActiveTab(tab)}
          >
            {tab}
          </button>
        ))}
      </nav>

      <Card className="match-centre-score" aria-live="polite">
        <div className="match-centre-score-head">
          <div className="match-centre-status">
            <Badge variant={scorecard.match.status === 'LIVE' ? 'live' : scorecard.match.status === 'COMPLETED' ? 'success' : 'neutral'}>
              {scorecard.match.status === 'LIVE' && <span className="live-dot" />}{scorecard.match.status}
            </Badge>
            {scorecard.match.status === 'LIVE' && (
              <Badge variant={connection === 'Connected' ? 'success' : connection === 'Reconnecting' ? 'warning' : 'neutral'}>
                <span className={`connection-dot connection-${connection.toLowerCase()}`} /> {connection}
              </Badge>
            )}
          </div>
          <span className="match-centre-updated">{isLive ? 'Live updates enabled' : 'Scorecard'}</span>
        </div>
        <div className="match-centre-score-body">
          <div className="score-main">
            <p className="eyebrow">{newestEvent?.battingTeamName || currentInnings?.score.innings.battingTeamName || 'MATCH SCORE'}</p>
            <strong>{currentRun ?? 0}/{currentWickets ?? 0}</strong>
            <span>Overs <b>{currentOvers}</b><span className="score-divider">·</span> Run rate <b>{runRate}</b></span>
            {currentInnings?.score.target && <small>Target {currentInnings.score.target}</small>}
          </div>
          <div className="latest-ball-panel">
            <div className="latest-ball-title"><Radio size={14} /><span>{newestEvent ? 'LATEST DELIVERY' : 'RECENT DELIVERY'}</span></div>
            {newestBall ? (
              <>
                <strong className={hasWicket(newestBall) ? 'wicket-text' : ''}>
                  {newestBall.overNumber}.{newestBall.ballNumber} <span>{displayBall(newestBall)}</span>
                </strong>
                <p>{newestBall.event?.delivery?.commentary || newestBall.commentary || 'Delivery recorded'}</p>
                <small>
                  {newestBall.event?.striker?.fullName || newestBall.striker?.fullName || 'Striker unavailable'}
                  {newestBall.event?.bowler?.fullName || newestBall.bowler?.fullName
                    ? ` · ${newestBall.event?.bowler?.fullName || newestBall.bowler?.fullName}`
                    : ''}
                </small>
              </>
            ) : <p className="muted">No deliveries recorded yet.</p>}
          </div>
        </div>
        {innings.length > 0 && (
          <div className="innings-score-strip">
            {innings.map((item) => (
              <div key={item.score.innings.id} className={item.score.innings.id === inningsId ? 'is-current-innings' : ''}>
                <span>{item.score.innings.battingTeamName || `Innings ${item.score.innings.inningsNumber}`}</span>
                <strong>{item.score.innings.totalRuns}/{item.score.innings.totalWickets}</strong>
                <small>{item.score.overs} overs</small>
              </div>
            ))}
          </div>
        )}
      </Card>

      {scorecard.match.resultSummary && <div className="match-result-banner"><Activity size={16} />{scorecard.match.resultSummary}</div>}

      {activeTab === 'Scorecard' && <section className="match-detail-grid">
        <Card className="scorecard-table-card">
          <div className="section-title-row"><div><p className="eyebrow">BATTERS</p><h2>Batting scorecard</h2></div></div>
          {battingRows.length
            ? <DataTable
              columns={[
                { key: 'playerName', label: 'Batter' },
                { key: 'runs', label: 'R' },
                { key: 'ballsFaced', label: 'B' },
                { key: 'fours', label: '4s' },
                { key: 'sixes', label: '6s' },
                { key: 'strikeRate', label: 'SR', render: (row) => row.strikeRate?.toFixed?.(2) ?? '—' },
                { key: 'dismissal', label: 'Dismissal' },
              ]}
              rows={battingRows}
              rowKey={(row) => row.playerId}
            />
            : <p className="table-placeholder">{scorecard.match.status === 'LIVE' ? 'Batting figures are not available yet.' : 'No batting scorecard data.'}</p>}
        </Card>

        <Card className="scorecard-table-card">
          <div className="section-title-row"><div><p className="eyebrow">BOWLERS</p><h2>Bowling scorecard</h2></div></div>
          {bowlingRows.length
            ? <DataTable
              columns={[
                { key: 'playerName', label: 'Bowler' },
                { key: 'legalBalls', label: 'O', render: (row) => formatOvers(row.legalBalls || 0) },
                { key: 'maidens', label: 'M' },
                { key: 'runsConceded', label: 'R' },
                { key: 'wickets', label: 'W' },
                { key: 'economyRate', label: 'Econ', render: (row) => row.economyRate?.toFixed?.(2) ?? '—' },
              ]}
              rows={bowlingRows}
              rowKey={(row) => row.playerId}
            />
            : <p className="table-placeholder">{scorecard.match.status === 'LIVE' ? 'Bowling figures are not available yet.' : 'No bowling scorecard data.'}</p>}
        </Card>
      </section>}

      {activeTab === 'Overs' && <Card className="over-summary-card">
        <div className="section-title-row">
          <div><p className="eyebrow">BALL BY BALL</p><h2>Over-by-over</h2></div>
          <span className="muted">{currentOversData.length} overs</span>
        </div>
        {currentOversData.length === 0
          ? <p className="table-placeholder">Over summaries will appear as deliveries are recorded.</p>
          : <div className="over-summary-list">
            {currentOversData.map((over) => (
              <div className="over-summary-row" key={`${over.inningsId}-${over.overNumber}`}>
                <div className="over-summary-label"><strong>Over {over.overNumber}</strong><span>{over.runs} run{over.runs === 1 ? '' : 's'}{over.wickets ? ` · ${over.wickets} wicket${over.wickets === 1 ? '' : 's'}` : ''}</span></div>
                <div className="over-balls">
                  {over.balls.map((ball) => (
                    <span
                      key={`${ball.inningsId}-${ball.sequenceNumber}`}
                      className={`ball-chip ${hasWicket(ball) ? 'ball-wicket' : ball.batsmanRuns >= 4 ? 'ball-boundary' : ''}`}
                      title={ball.commentary || undefined}
                    >
                      {displayBall(ball)}
                    </span>
                  ))}
                </div>
              </div>
            ))}
          </div>}
      </Card>}

      {activeTab === 'Commentary' && (
        <MatchToolsPage mode="commentary" matchId={id} showHeader={false} />
      )}
      {activeTab === 'Predictions' && (
        <MatchToolsPage mode="predictions" matchId={id} showHeader={false} />
      )}
      {activeTab === 'Leaderboard' && (
        <MatchToolsPage mode="leaderboard" matchId={id} showHeader={false} />
      )}
      {activeTab === 'Chat' && (
        <MatchToolsPage mode="chat" matchId={id} showHeader={false}
          stompClient={stompClientRef.current} stompReady={connection === 'Connected'} />
      )}
      {activeTab === 'Ask the Match' && (
        <MatchToolsPage mode="assistant" matchId={id} showHeader={false} />
      )}

      {!isLive && innings.length === 0 && (
        <EmptyState title="No innings have started" description="The scorecard will populate when the match begins." />
      )}
    </>
  )
}
