import { useCallback, useEffect, useState } from 'react'
import { Client } from '@stomp/stompjs'
import { api, getApiErrorMessage } from '../api/client.js'
import { useAuth } from '../auth/AuthContext.jsx'
import { Badge, Button, Card, DataTable } from '../components/ui/index.jsx'
import { EmptyState, ErrorState, LoadingState, PageHeader } from '../components/common/PageComponents.jsx'

const WS_URL = import.meta.env.VITE_WS_URL
  || `${window.location.protocol === 'https:' ? 'wss:' : 'ws:'}//${window.location.host}/ws-stomp`

const PAGE_META = {
  predictions: { title: 'Predictions', description: 'Predict runs for an upcoming over before the first delivery locks it.' },
  leaderboard: { title: 'Leaderboard', description: 'Match points and prediction accuracy, calculated from persisted results.' },
  chat: { title: 'Match Chat', description: 'Chat with fans following the selected match.' },
  assistant: { title: 'Ask the Match', description: 'Answers are calculated from stored scorecard and delivery data.' },
  commentary: { title: 'Commentary', description: 'Delivery-by-delivery commentary generated asynchronously from recorded facts.' },
}

function endpoint(matchId, suffix = '') {
  return `/api/matches/${matchId}${suffix}`
}

export function MatchToolsPage({
  mode,
  matchId: routeMatchId,
  showHeader = true,
  stompClient = null,
  stompReady = false,
}) {
  const { token, user } = useAuth()
  const [matches, setMatches] = useState([])
  const [matchesError, setMatchesError] = useState('')
  const [routeMatch, setRouteMatch] = useState(null)
  const [selectedMatchId, setSelectedMatchId] = useState('')
  const activeId = routeMatchId || selectedMatchId
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [notice, setNotice] = useState('')
  const [predictionForm, setPredictionForm] = useState({ innings: '1', over: '1', bucket: '0-5' })
  const [chatText, setChatText] = useState('')
  const [question, setQuestion] = useState('')
  const [answer, setAnswer] = useState('')

  useEffect(() => {
    let active = true
    if (routeMatchId) {
      api.get(endpoint(routeMatchId))
        .then(({ data: item }) => { if (active) setRouteMatch(item) })
        .catch((cause) => { if (active) setMatchesError(getApiErrorMessage(cause, 'Unable to load the selected match.')) })
      return () => { active = false }
    }
    api.get('/api/matches')
      .then(({ data: items }) => {
        if (!active) return
        setMatches(items)
        if (items.length) {
          const first = items.find((item) => item.status === 'LIVE') || items[0]
          setSelectedMatchId((current) => current || String(first.id))
        }
      })
      .catch((cause) => {
        if (active) setMatchesError(getApiErrorMessage(cause, 'Unable to load matches.'))
      })
    return () => { active = false }
  }, [routeMatchId])

  const load = useCallback(async (signal) => {
    if (!activeId) return null
    const root = endpoint(activeId)
    if (mode === 'predictions') {
      const requests = [
        api.get(`${root}/scorecard`, { signal }),
        api.get(`${root}/overs`, { signal }),
      ]
      if (user?.role === 'FAN') requests.push(api.get(`${root}/predictions/me`, { signal }))
      const [scorecard, overs, mine] = await Promise.all(requests)
      return { scorecard: scorecard.data, overs: overs.data, predictions: mine?.data || [] }
    }
    if (mode === 'leaderboard') {
      const response = await api.get(`${root}/leaderboard`, { signal })
      return response.data
    }
    if (mode === 'chat') {
      const response = await api.get(`${root}/chat?limit=100`, { signal })
      return response.data
    }
    if (mode === 'commentary') {
      const response = await api.get(`${root}/commentary?limit=100`, { signal })
      return response.data
    }
    return null
  }, [activeId, mode, user?.role])

  const refresh = useCallback(async () => {
    if (!activeId) return
    const controller = new AbortController()
    setLoading(true)
    setError('')
    try {
      setData(await load(controller.signal))
    } catch (cause) {
      setError(getApiErrorMessage(cause, 'Unable to load this match feature.'))
    } finally {
      setLoading(false)
    }
  }, [activeId, load])

  useEffect(() => {
    const controller = new AbortController()
    if (!activeId) return undefined
    let active = true
    setData(null)
    setLoading(true)
    setError('')
    load(controller.signal)
      .then((result) => { if (active) setData(result) })
      .catch((cause) => { if (active) setError(getApiErrorMessage(cause, 'Unable to load this match feature.')) })
      .finally(() => { if (active) setLoading(false) })
    return () => {
      active = false
      controller.abort()
    }
  }, [activeId, load])

  const currentMatch = matches.find((item) => String(item.id) === String(activeId)) || routeMatch
  const scorecard = data?.scorecard
  const innings = scorecard?.innings || []
  const currentInnings = innings.find((item) => item.score.innings.status === 'IN_PROGRESS')
    || innings[innings.length - 1]
  const selectedInnings = innings.find((item) => String(item.score.innings.inningsNumber) === predictionForm.innings)
  const isLocked = !currentMatch || currentMatch.status !== 'LIVE'
    || !selectedInnings
    || selectedInnings.score.innings.status !== 'IN_PROGRESS'
    || (data?.overs || []).some((over) => over.inningsId === selectedInnings.score.innings.id
      && over.overNumber === Number(predictionForm.over))
  const myPrediction = (data?.predictions || []).find((item) => (
    item.innings === Number(predictionForm.innings) && item.over === Number(predictionForm.over)
  ))
  const chatTopicMatchId = currentMatch?.id

  useEffect(() => {
    if (mode !== 'chat' || !token || !chatTopicMatchId) return undefined
    let active = true
    const handleChatFrame = (frame) => {
      if (!active) return
      try {
        const incoming = JSON.parse(frame.body)
        setData((current) => {
          const messages = Array.isArray(current) ? current : []
          if (messages.some((message) => message.id === incoming.id)) return messages
          return [...messages, incoming].slice(-100)
        })
      } catch {
        setNotice('A live chat update could not be read.')
      }
    }
    if (stompClient) {
      if (!stompReady) return undefined
      const subscription = stompClient.subscribe(`/topic/matches/${chatTopicMatchId}/chat`, handleChatFrame)
      return () => {
        active = false
        subscription.unsubscribe()
      }
    }
    const client = new Client({
      brokerURL: WS_URL,
      connectHeaders: { Authorization: `Bearer ${token}` },
      reconnectDelay: 5000,
      onConnect: () => {
        if (!active) return
        client.subscribe(`/topic/matches/${chatTopicMatchId}/chat`, handleChatFrame)
      },
    })
    client.activate()
    return () => {
      active = false
      void client.deactivate()
    }
  }, [chatTopicMatchId, mode, stompClient, stompReady, token])

  useEffect(() => {
    if (mode !== 'predictions' || !currentInnings) return
    setPredictionForm((current) => ({
      ...current,
      innings: String(currentInnings.score.innings.inningsNumber),
      over: String(Math.floor(currentInnings.score.innings.legalBalls / 6) + 1),
    }))
  }, [currentInnings?.score.innings.id, mode])

  async function submitPrediction(event) {
    event.preventDefault()
    setBusy(true)
    setNotice('')
    try {
      await api.post(endpoint(activeId, '/predictions'), {
        innings: Number(predictionForm.innings),
        over: Number(predictionForm.over),
        bucket: predictionForm.bucket,
      })
      setNotice('Prediction saved.')
      await refresh()
    } catch (cause) {
      setNotice(getApiErrorMessage(cause, 'Unable to save this prediction.'))
      await refresh()
    } finally {
      setBusy(false)
    }
  }

  async function submitChat(event) {
    event.preventDefault()
    if (!chatText.trim()) return
    setBusy(true)
    setNotice('')
    try {
      const { data: accepted } = await api.post(endpoint(activeId, '/chat'), { text: chatText.trim() })
      setData((current) => {
        const messages = Array.isArray(current) ? current : []
        return messages.some((item) => item.id === accepted.id) ? messages : [...messages, accepted].slice(-100)
      })
      setChatText('')
    } catch (cause) {
      setNotice(getApiErrorMessage(cause, 'Unable to send this message.'))
    } finally {
      setBusy(false)
    }
  }

  async function submitQuestion(event) {
    event.preventDefault()
    setBusy(true)
    setAnswer('')
    setNotice('')
    try {
      const { data: result } = await api.post(endpoint(activeId, '/ask'), { question: question.trim() })
      setAnswer(result.answer)
    } catch (cause) {
      setNotice(getApiErrorMessage(cause, 'Unable to answer this question.'))
    } finally {
      setBusy(false)
    }
  }

  if (!PAGE_META[mode]) return <EmptyState title="Feature unavailable" description="This match feature is not configured." />
  const meta = PAGE_META[mode]
  if (matchesError && !matches.length) return <ErrorState error={matchesError} />
  if (!activeId && !matches.length) return <LoadingState label="Finding a match…" />
  if (loading && data == null && mode !== 'assistant') return <LoadingState label={`Loading ${meta.title.toLowerCase()}…`} />
  if (error && data == null && mode !== 'assistant') return <ErrorState error={error} onRetry={refresh} />

  return (
    <>
      {showHeader && <PageHeader eyebrow="MATCH EXPERIENCE" title={meta.title} description={meta.description} />}
      <Card className="match-tool-card">
        <div className="match-tool-toolbar">
          <label className="match-tool-field">
            <span>Match</span>
            <select value={activeId || ''} disabled={Boolean(routeMatchId)} onChange={(event) => setSelectedMatchId(event.target.value)}>
              {matches.map((match) => (
                <option key={match.id} value={match.id}>
                  {match.matchName} · {match.status}
                </option>
              ))}
            </select>
          </label>
          {currentMatch && <Badge variant={currentMatch.status === 'LIVE' ? 'live' : 'neutral'}>{currentMatch.status}</Badge>}
          {error && <span className="match-tool-error">{error}</span>}
        </div>

        {mode === 'predictions' && (
          <>
            <div className="section-title-row"><div><p className="eyebrow">YOUR PICKS</p><h2>Runs in an over</h2></div></div>
            {user?.role !== 'FAN'
              ? <EmptyState title="Fan account required" description="Only FAN users can submit predictions." />
              : (
                <form className="match-tool-form" onSubmit={submitPrediction}>
                  <label className="match-tool-field"><span>Innings</span>
                    <select value={predictionForm.innings} onChange={(event) => setPredictionForm((value) => ({ ...value, innings: event.target.value }))}>
                      {innings.map((item) => <option key={item.score.innings.id} value={item.score.innings.inningsNumber}>Innings {item.score.innings.inningsNumber}</option>)}
                    </select>
                  </label>
                  <label className="match-tool-field"><span>Over</span>
                    <input type="number" min="1" value={predictionForm.over} onChange={(event) => setPredictionForm((value) => ({ ...value, over: event.target.value }))} />
                  </label>
                  <label className="match-tool-field"><span>Runs bucket</span>
                    <select value={predictionForm.bucket} onChange={(event) => setPredictionForm((value) => ({ ...value, bucket: event.target.value }))}>
                      <option>0-5</option><option>6-10</option><option>11+</option>
                    </select>
                  </label>
                  <div className="match-tool-action">
                    <Button type="submit" disabled={busy || isLocked || Boolean(myPrediction)}>
                      {myPrediction ? 'Prediction locked' : isLocked ? 'Over locked' : busy ? 'Saving…' : 'Submit prediction'}
                    </Button>
                    {(isLocked || myPrediction) && <Badge variant="warning">LOCKED</Badge>}
                  </div>
                  {notice && <p className="match-tool-notice" role="status">{notice}</p>}
                </form>
              )}
            <DataTable
              columns={[
                { key: 'innings', label: 'Innings' },
                { key: 'over', label: 'Over' },
                { key: 'bucket', label: 'Pick' },
                { key: 'actualBucket', label: 'Actual', render: (row) => row.actualBucket || 'Pending' },
                { key: 'points', label: 'Points' },
              ]}
              rows={data?.predictions || []}
              rowKey={(row) => row.id}
              emptyMessage="No predictions submitted for this match."
            />
          </>
        )}

        {mode === 'leaderboard' && (
          <DataTable
            columns={[
              { key: 'rank', label: 'Rank' }, { key: 'name', label: 'Fan' },
              { key: 'points', label: 'Points' }, { key: 'correctPredictions', label: 'Correct' },
              { key: 'totalPredictions', label: 'Total' },
            ]}
            rows={data?.leaderboard || []}
            rowKey={(row) => row.userId}
            emptyMessage="No predictions have been scored yet."
          />
        )}

        {mode === 'chat' && (
          <div className="match-chat">
            <div className="match-chat-list" aria-live="polite">
              {(Array.isArray(data) ? data : []).map((message) => (
                <article className="match-chat-message" key={message.id}>
                  <div><strong>{message.senderName}</strong><time>{new Date(message.createdAt).toLocaleTimeString()}</time></div>
                  <p>{message.text}</p>
                </article>
              ))}
              {!data?.length && <p className="muted">No messages yet. Start the conversation.</p>}
            </div>
            {user?.role === 'FAN'
              ? <form className="match-tool-form match-chat-form" onSubmit={submitChat}>
                <label className="match-tool-field"><span>Message</span>
                  <textarea maxLength="500" value={chatText} onChange={(event) => setChatText(event.target.value)} placeholder="Keep it respectful and about the match." />
                </label>
                <Button type="submit" disabled={busy || !chatText.trim()}>{busy ? 'Sending…' : 'Send message'}</Button>
              </form>
              : <p className="muted">Only FAN users can send match chat messages.</p>}
            {notice && <p className="match-tool-notice" role="status">{notice}</p>}
          </div>
        )}

        {mode === 'assistant' && (
          <form className="match-tool-form" onSubmit={submitQuestion}>
            <label className="match-tool-field"><span>Question</span>
              <input value={question} maxLength="300" onChange={(event) => setQuestion(event.target.value)} placeholder="Who is the top scorer?" />
            </label>
            <Button type="submit" disabled={busy || !question.trim()}>{busy ? 'Checking match data…' : 'Ask'}</Button>
            {answer && <p className="match-tool-answer" role="status">{answer}</p>}
            {notice && <p className="match-tool-notice" role="alert">{notice}</p>}
          </form>
        )}

        {mode === 'commentary' && (
          <div className="match-commentary-list">
            {(data || []).map((item) => (
              <article key={item.ballId} className="match-commentary-item">
                <Badge variant="neutral">Ball {item.ballId}</Badge><p>{item.text}</p>
              </article>
            ))}
            {!data?.length && <p className="muted">Commentary will appear as recorded deliveries are processed.</p>}
          </div>
        )}

        {mode !== 'assistant' && <Button variant="ghost" size="small" type="button" onClick={refresh} disabled={loading}>Refresh data</Button>}
      </Card>
    </>
  )
}
