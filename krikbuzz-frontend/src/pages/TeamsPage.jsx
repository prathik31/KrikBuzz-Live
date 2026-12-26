import { useCallback, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { Pencil, Plus, RotateCcw, Trash2 } from 'lucide-react'
import { api, getApiErrorMessage } from '../api/client.js'
import { useApiResource } from '../hooks/useApiResource.js'
import { Badge, Button, Card, DataTable, Modal } from '../components/ui/index.jsx'
import { EmptyState, ErrorState, LoadingState, PageHeader } from '../components/common/PageComponents.jsx'
import { useToast } from '../components/ui/index.jsx'

const EMPTY_TEAM = { teamName: '', shortName: '', country: '', logoUrl: '' }

export function TeamsPage({ manage = false }) {
  const notify = useToast()
  const request = useCallback(async (signal) => {
    const { data } = await api.get('/api/teams', { signal })
    return data
  }, [])
  const { data: teams, loading, error, refresh } = useApiResource('teams', request)
  const [selected, setSelected] = useState(null)
  const [form, setForm] = useState(EMPTY_TEAM)
  const [formOpen, setFormOpen] = useState(false)
  const [deleting, setDeleting] = useState(null)
  const [saving, setSaving] = useState(false)
  const [actionError, setActionError] = useState('')

  function openCreate() {
    setSelected(null)
    setForm(EMPTY_TEAM)
    setActionError('')
    setFormOpen(true)
  }

  function openEdit(team) {
    setSelected(team)
    setForm({
      teamName: team.teamName || '',
      shortName: team.shortName || '',
      country: team.country || '',
      logoUrl: team.logoUrl || '',
    })
    setActionError('')
    setFormOpen(true)
  }

  async function submit(event) {
    event.preventDefault()
    setSaving(true)
    setActionError('')
    try {
      if (selected) await api.put(`/api/teams/${selected.id}`, form)
      else await api.post('/api/teams', form)
      setFormOpen(false)
      refresh()
      notify(selected ? 'Team updated.' : 'Team created.', 'success')
    } catch (cause) {
      setActionError(getApiErrorMessage(cause, 'Unable to save this team.'))
    } finally {
      setSaving(false)
    }
  }

  async function removeTeam() {
    if (!deleting) return
    setSaving(true)
    setActionError('')
    try {
      const { data } = await api.delete(`/api/teams/${deleting.id}`)
      setDeleting(null)
      refresh()
      notify(data.archived ? 'Team archived; match history is preserved.' : 'Team deleted.', 'success')
    } catch (cause) {
      setActionError(getApiErrorMessage(cause, 'Unable to delete this team.'))
    } finally {
      setSaving(false)
    }
  }

  async function restoreTeam(team) {
    try {
      await api.post(`/api/teams/${team.id}/restore`)
      refresh()
      notify('Team restored.', 'success')
    } catch (cause) {
      notify(getApiErrorMessage(cause, 'Unable to restore this team.'), 'error')
    }
  }

  if (loading && !teams) return <LoadingState label="Loading teams…" />
  if (error && !teams) return <ErrorState error={getApiErrorMessage(error)} onRetry={refresh} />

  const columns = [
    { key: 'teamName', label: 'Team', render: (team) => <><Link className="table-link" to={`/teams/${team.id}`}>{team.teamName}</Link>{team.archived && <Badge variant="neutral">Archived</Badge>}</> },
    { key: 'shortName', label: 'Short name', render: (team) => <Badge>{team.shortName}</Badge> },
    { key: 'country', label: 'Country' },
    ...(manage ? [{
      key: 'actions',
      label: 'Actions',
      render: (team) => (
        <div className="table-actions">
          {team.archived
            ? <Button variant="ghost" size="small" aria-label={`Restore ${team.teamName}`} onClick={() => restoreTeam(team)}><RotateCcw size={14} /></Button>
            : <>
              <Button variant="ghost" size="small" aria-label={`Edit ${team.teamName}`} onClick={() => openEdit(team)}><Pencil size={14} /></Button>
              <Button variant="ghost" size="small" aria-label={`Remove ${team.teamName}`} onClick={() => { setDeleting(team); setActionError('') }}><Trash2 size={14} /></Button>
            </>}
        </div>
      ),
    }] : []),
  ]

  return (
    <>
      <PageHeader
        eyebrow={manage ? 'ADMIN WORKSPACE' : 'COMPETITION'}
        title={manage ? 'Team management' : 'Teams'}
        description={manage ? 'Maintain teams used in match fixtures and player rosters.' : 'Explore the teams represented in the current competition.'}
        actions={manage && <Button onClick={openCreate}><Plus size={15} /> Add team</Button>}
      />
      {error && <ErrorState error={getApiErrorMessage(error)} onRetry={refresh} />}
      {(manage ? teams : teams?.filter((team) => !team.archived))?.length
        ? <Card className="table-card"><DataTable columns={columns} rows={manage ? teams : teams.filter((team) => !team.archived)} rowKey={(team) => team.id} /></Card>
        : <EmptyState title="No teams have been added" description={manage ? 'Add a team before scheduling a match or assigning players.' : 'Team information will appear here when available.'} />}

      <Modal open={formOpen} title={selected ? 'Edit team' : 'Add team'} onClose={() => !saving && setFormOpen(false)}>
        <form className="management-form" onSubmit={submit}>
          <label>Team name<input required maxLength={120} value={form.teamName} onChange={(event) => setForm({ ...form, teamName: event.target.value })} /></label>
          <div className="form-grid">
            <label>Short name<input required maxLength={12} value={form.shortName} onChange={(event) => setForm({ ...form, shortName: event.target.value })} /></label>
            <label>Country<input required maxLength={100} value={form.country} onChange={(event) => setForm({ ...form, country: event.target.value })} /></label>
          </div>
          <label>Logo URL <span className="optional-label">Optional</span><input type="url" maxLength={500} value={form.logoUrl} onChange={(event) => setForm({ ...form, logoUrl: event.target.value })} /></label>
          {actionError && <p className="form-error" role="alert">{actionError}</p>}
          <div className="modal-actions">
            <Button variant="secondary" type="button" disabled={saving} onClick={() => setFormOpen(false)}>Cancel</Button>
            <Button type="submit" disabled={saving}>{saving ? 'Saving…' : selected ? 'Save changes' : 'Create team'}</Button>
          </div>
        </form>
      </Modal>

      <Modal open={Boolean(deleting)} title="Remove team" onClose={() => !saving && setDeleting(null)}>
        <div className="confirm-content">
          <p>Remove <strong>{deleting?.teamName}</strong>? Teams with match history or player records are archived so existing records remain intact.</p>
          {actionError && <p className="form-error" role="alert">{actionError}</p>}
          <div className="modal-actions">
            <Button variant="secondary" disabled={saving} onClick={() => setDeleting(null)}>Cancel</Button>
            <Button variant="danger" disabled={saving} onClick={removeTeam}>{saving ? 'Removing…' : 'Remove team'}</Button>
          </div>
        </div>
      </Modal>
    </>
  )
}

export function TeamDetailPage() {
  const { teamId } = useParams()
  const id = Number(teamId)
  const request = useCallback(async (signal) => {
    const [teamResponse, playersResponse] = await Promise.all([
      api.get(`/api/teams/${id}`, { signal }),
      api.get(`/api/teams/${id}/players`, { signal }),
    ])
    return { team: teamResponse.data, players: playersResponse.data }
  }, [id])
  const { data, loading, error, refresh } = useApiResource(`team-${id}`, request, { enabled: Number.isSafeInteger(id) && id > 0 })

  if (!Number.isSafeInteger(id) || id < 1) return <EmptyState title="Invalid team" description="This team link does not contain a valid team ID." action={{ to: '/teams', label: 'Browse teams' }} />
  if (loading && !data) return <LoadingState label="Loading team…" />
  if (error && !data) return <ErrorState error={getApiErrorMessage(error)} onRetry={refresh} />
  if (!data) return <EmptyState title="Team unavailable" description="This team could not be found." action={{ to: '/teams', label: 'Browse teams' }} />

  return (
    <>
      <PageHeader eyebrow={data.team.country} title={data.team.teamName} description={`Team roster · ${data.team.shortName}${data.team.archived ? ' · Archived' : ''}`} actions={<Link className="back-link" to="/teams">← All teams</Link>} />
      <section className="team-detail-grid">
        <Card className="team-identity-card">
          <span className="team-monogram">{data.team.shortName}</span>
          <div><p className="eyebrow">COUNTRY</p><h2>{data.team.country}</h2></div>
          <Badge>Team #{data.team.id}</Badge>
        </Card>
        <Card className="team-roster-card">
          <div className="section-title-row"><div><p className="eyebrow">ROSTER</p><h2>Players</h2></div><Badge>{data.players.length}</Badge></div>
          {data.players.length
            ? <div className="roster-list">
              {data.players.map((player) => (
                <div className="roster-row" key={player.id}>
                  <span className="roster-initial">{player.fullName.split(/\s+/).map((part) => part[0]).slice(0, 2).join('').toUpperCase()}</span>
                  <div><strong>{player.fullName}</strong><small>{player.role.replaceAll('_', ' ')}</small></div>
                  {player.archived && <Badge variant="neutral">Archived</Badge>}
                  {player.jerseyNumber && <Badge>#{player.jerseyNumber}</Badge>}
                </div>
              ))}
            </div>
            : <p className="muted">No player roster is available for this team.</p>}
        </Card>
      </section>
    </>
  )
}
