import { ArrowLeft, CircleHelp } from 'lucide-react'
import { Link, useParams } from 'react-router-dom'
import { Card } from '../components/ui/index.jsx'
import { PageHeader } from '../components/common/PageComponents.jsx'

const TITLES = {
  predictions: 'Predictions',
  leaderboard: 'Leaderboard',
  assistant: 'AI Assistant',
  activity: 'Platform activity',
  notifications: 'Notifications',
  profile: 'Profile',
}

export function ComingSoonPage() {
  const { feature } = useParams()
  const title = TITLES[feature] || 'More from Krikbuzz Live'
  return (
    <>
      <PageHeader eyebrow="COMING SOON" title={title} description="This feature is not available in the current Krikbuzz API." />
      <Card className="coming-soon-card">
        <span className="coming-soon-icon"><CircleHelp size={22} /></span>
        <div>
          <h2>Built on real match data</h2>
          <p>We’ll bring this experience here when the supporting service is available. No placeholder stats or simulated results are shown.</p>
          <Link className="text-action" to="/fan"><ArrowLeft size={14} /> Back to your home</Link>
        </div>
      </Card>
    </>
  )
}
