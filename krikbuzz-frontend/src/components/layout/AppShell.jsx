import { useState } from 'react'
import {
  Activity,
  CalendarDays,
  ChartNoAxesCombined,
  ChevronLeft,
  ChevronRight,
  CircleHelp,
  ClipboardList,
  House,
  LogOut,
  Menu,
  Radio,
  Shield,
  Trophy,
  Users,
  X,
} from 'lucide-react'
import { NavLink } from 'react-router-dom'
import { Badge, Button } from '../ui/index.jsx'

const FAN_NAVIGATION = [
  { label: 'Home', path: '/fan', icon: House },
  { label: 'Live Matches', path: '/matches/live', icon: Radio },
  { label: 'Match Centre', path: '/match-centre', icon: Activity },
  { label: 'Upcoming Matches', path: '/matches/upcoming', icon: CalendarDays },
  { label: 'Completed Matches', path: '/matches/completed', icon: Trophy },
  { label: 'Teams', path: '/teams', icon: Shield },
  { label: 'Players', path: '/players', icon: Users },
  { label: 'Predictions', path: '/predictions', icon: ChartNoAxesCombined },
  { label: 'Leaderboard', path: '/leaderboard', icon: Trophy },
  { label: 'Match Analytics', path: '/analytics', icon: Activity },
  { label: 'AI Assistant', path: '/assistant', icon: Activity },
  { label: 'Match Chat', path: '/chat', icon: CircleHelp },
]

const ADMIN_NAVIGATION = [
  { label: 'Admin Overview', path: '/admin', icon: House },
  { label: 'Live Matches', path: '/matches/live', icon: Radio },
  { label: 'Match Centre', path: '/match-centre', icon: Activity },
  { label: 'Match Management', path: '/admin/matches', icon: ClipboardList },
  { label: 'Upcoming Matches', path: '/matches/upcoming', icon: CalendarDays },
  { label: 'Completed Matches', path: '/matches/completed', icon: Trophy },
  { label: 'Team Management', path: '/admin/teams', icon: Shield },
  { label: 'Player Management', path: '/admin/players', icon: Users },
  { label: 'Simulator Control', path: '/admin/simulator', icon: Activity },
  { label: 'Match Analytics', path: '/analytics', icon: ChartNoAxesCombined },
  { label: 'Platform Activity', path: '/coming-soon/activity', icon: CircleHelp },
]

function initialsFor(user) {
  const name = user?.name || user?.email || ''
  return name
    .split(/[\s@._-]+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0].toUpperCase())
    .join('') || (user ? 'KL' : 'G')
}

export function Sidebar({ role, activePage, collapsed, onToggleCollapsed, mobileOpen, onClose }) {
  const navigation = role === 'ADMIN' ? ADMIN_NAVIGATION : FAN_NAVIGATION
  const activeItem = activePage || (role === 'ADMIN' ? 'Live Matches' : 'Match Centre')

  return (
    <>
      {mobileOpen && <button className="sidebar-backdrop" aria-label="Close navigation" onClick={onClose} />}
      <aside className={`app-sidebar ${collapsed ? 'is-collapsed' : ''} ${mobileOpen ? 'is-mobile-open' : ''}`}>
        <div className="sidebar-brand">
          <span className="brand-mark" aria-hidden="true">K</span>
          <span className="brand-wordmark">KRIKBUZZ <span>LIVE</span></span>
          <button className="icon-button mobile-close" type="button" aria-label="Close navigation" onClick={onClose}>
            <X size={19} aria-hidden="true" />
          </button>
        </div>

        <div className="sidebar-section-label">WORKSPACE</div>
        <nav
          className="sidebar-navigation"
          aria-label={`${role === 'ADMIN' ? 'Admin' : role === 'FAN' ? 'Fan' : 'Account'} navigation`}
        >
          {navigation.map(({ label, path, icon: Icon }) => {
            const active = label === activeItem
            return (
              <NavLink
                key={label}
                className={`nav-item ${active ? 'is-active' : ''}`}
                to={path}
                end
                title={collapsed ? label : undefined}
                onClick={onClose}
              >
                <Icon size={18} strokeWidth={active ? 2.2 : 1.8} aria-hidden="true" />
                <span className="nav-label">{label}</span>
                {path.startsWith('/coming-soon/') && <span className="nav-soon">SOON</span>}
              </NavLink>
            )
          })}
        </nav>

        <div className="sidebar-footer">
          <div className="sidebar-footer-icon"><Activity size={17} aria-hidden="true" /></div>
          <div>
            <strong>Live score engine</strong>
            <span>Delivery events via STOMP</span>
          </div>
        </div>
        <Button
          className="sidebar-collapse"
          variant="ghost"
          size="small"
          type="button"
          aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
          onClick={onToggleCollapsed}
        >
          {collapsed ? <ChevronRight size={17} /> : <ChevronLeft size={17} />}
          <span>{collapsed ? 'Expand menu' : 'Collapse menu'}</span>
        </Button>
      </aside>
    </>
  )
}

export function TopNavigation({
  activePage,
  user,
  role,
  roleLabel,
  isAuthenticated,
  isLive,
  onLogout,
  mobileOpen,
  onOpenNavigation,
}) {
  return (
    <header className="app-header">
      <div className="header-leading">
        <button
          className="icon-button mobile-menu-button"
          type="button"
          aria-label="Open navigation"
          aria-expanded={mobileOpen}
          onClick={onOpenNavigation}
        >
          <Menu size={20} aria-hidden="true" />
        </button>
        <div className="header-page">
          <span className="header-kicker">KRIKBUZZ LIVE</span>
          <strong>{activePage || 'Match Centre'}</strong>
        </div>
      </div>
      <div className="header-actions">
        {isLive && <Badge variant="live"><span className="live-dot" /> LIVE MATCH</Badge>}
        <div className="profile-block">
          <span className="avatar">{initialsFor(user)}</span>
          <span className="profile-details">
            <strong>{user?.name || user?.email || (isAuthenticated ? 'Account profile unavailable' : 'Guest viewer')}</strong>
            <span>{roleLabel}</span>
          </span>
          <Badge variant={role === 'ADMIN' ? 'gold' : 'neutral'}>{roleLabel}</Badge>
        </div>
        {onLogout && (
          <Button className="logout-button" variant="ghost" size="small" type="button" onClick={onLogout}>
            <LogOut size={15} aria-hidden="true" />
            <span>Sign out</span>
          </Button>
        )}
      </div>
    </header>
  )
}

export function AppShell({
  children,
  user,
  onLogout,
  isAuthenticated = false,
  isLive = false,
  activePage,
}) {
  const [collapsed, setCollapsed] = useState(false)
  const [mobileOpen, setMobileOpen] = useState(false)
  const role = user?.role === 'ADMIN' ? 'ADMIN' : user?.role === 'FAN' ? 'FAN' : null
  const roleLabel = role || (isAuthenticated ? 'ROLE UNAVAILABLE' : 'GUEST')

  return (
    <div className={`app-frame ${collapsed ? 'sidebar-collapsed' : ''} ${mobileOpen ? 'mobile-nav-open' : ''}`}>
      <Sidebar
        role={role}
        activePage={activePage}
        collapsed={collapsed}
        onToggleCollapsed={() => setCollapsed((value) => !value)}
        mobileOpen={mobileOpen}
        onClose={() => setMobileOpen(false)}
      />
      <div className="app-content">
        <TopNavigation
          activePage={activePage}
          user={user}
          role={role}
          roleLabel={roleLabel}
          isAuthenticated={isAuthenticated}
          isLive={isLive}
          onLogout={onLogout}
          mobileOpen={mobileOpen}
          onOpenNavigation={() => setMobileOpen(true)}
        />
        <main className="app-main">{children}</main>
      </div>
    </div>
  )
}
