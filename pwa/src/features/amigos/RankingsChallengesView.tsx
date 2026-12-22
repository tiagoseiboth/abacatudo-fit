import { Bell, CalendarClock, Plus, Trophy } from 'lucide-react';
import { useMemo, useState } from 'react';
import type {
  GroupChallengeDto,
  GroupDto,
  SocialProfileDto,
  WorkoutCheckinDto,
  WorkoutMeetupDto,
  WorkoutMeetupRsvpDto,
} from '../../data/remote/supabaseSocialClient';
import { todayLocalDateIso } from '../../domain/calculators';
import type { MeetupRsvpStatus } from '../../domain/models';

interface RankingsChallengesViewProps {
  currentUserId: string;
  groups: GroupDto[];
  selectedGroupId: string | null;
  profilesById: Map<string, SocialProfileDto>;
  memberIdsByGroup: Map<string, Set<string>>;
  checkins: WorkoutCheckinDto[];
  challenges: GroupChallengeDto[];
  meetups: WorkoutMeetupDto[];
  rsvps: WorkoutMeetupRsvpDto[];
  onCreateChallenge: (groupId: string, title: string, targetCount: number) => Promise<void>;
  onRespondMeetup: (meetupId: string, status: MeetupRsvpStatus) => Promise<void>;
  onSendNudge: (groupId: string, targetUserId: string) => Promise<void>;
}

export function RankingsChallengesView({
  currentUserId,
  groups,
  selectedGroupId,
  profilesById,
  memberIdsByGroup,
  checkins,
  challenges,
  meetups,
  rsvps,
  onCreateChallenge,
  onRespondMeetup,
  onSendNudge,
}: RankingsChallengesViewProps) {
  const [newChallengeTitle, setNewChallengeTitle] = useState('');
  const [newChallengeTarget, setNewChallengeTarget] = useState('12');
  const [showChallengeForm, setShowChallengeForm] = useState(false);

  const activeGroupId =
    selectedGroupId && groups.some((g) => g.id === selectedGroupId) ? selectedGroupId : groups[0]?.id ?? null;

  const ranking = useMemo(() => {
    if (!activeGroupId) return [];
    const members = memberIdsByGroup.get(activeGroupId) ?? new Set<string>();
    const counts = new Map<string, Set<string>>();
    for (const uid of members) counts.set(uid, new Set());
    for (const c of checkins) {
      if (c.group_ids?.includes(activeGroupId) || members.has(c.user_id)) {
        const set = counts.get(c.user_id) ?? new Set<string>();
        set.add(c.workout_date);
        counts.set(c.user_id, set);
      }
    }
    return Array.from(counts.entries())
      .map(([userId, days]) => ({
        userId,
        name: profilesById.get(userId)?.display_name ?? 'Atleta',
        trainedDays: days.size,
      }))
      .sort((a, b) => b.trainedDays - a.trainedDays);
  }, [activeGroupId, memberIdsByGroup, checkins, profilesById]);

  const groupChallenges = activeGroupId ? challenges.filter((c) => c.group_id === activeGroupId) : [];
  const groupMeetups = activeGroupId ? meetups.filter((m) => m.group_id === activeGroupId) : [];
  const myRsvpMap = new Map(
    rsvps.filter((r) => r.user_id === currentUserId).map((r) => [r.meetup_id, r.status]),
  );

  if (!activeGroupId) {
    return (
      <div className="card empty-state">
        <p style={{ margin: 0 }}>Entre em um grupo para ver rankings, desafios e encontros GymBro.</p>
      </div>
    );
  }

  return (
    <div className="stack-md">
      <div className="card stack-sm">
        <div className="row">
          <Trophy size={18} color="var(--dropset)" />
          <h3 className="section-title">Ranking de dias treinados</h3>
        </div>
        {ranking.map((item, idx) => (
          <div key={item.userId} className="row-between" style={{ padding: '6px 0', borderBottom: '1px solid var(--border)' }}>
            <div className="row">
              <strong style={{ width: 22 }}>{idx + 1}º</strong>
              <span>{item.name}</span>
            </div>
            <div className="row">
              <span className="badge badge-primary">{item.trainedDays} dias</span>
              {item.userId !== currentUserId && (
                <button
                  type="button"
                  className="icon-btn"
                  title="Enviar cutucada amigável"
                  aria-label={`Cutucar ${item.name}`}
                  onClick={() => void onSendNudge(activeGroupId, item.userId)}
                >
                  <Bell size={16} color="var(--primary)" />
                </button>
              )}
            </div>
          </div>
        ))}
      </div>

      <div className="card stack-sm">
        <div className="row-between">
          <h3 className="section-title">Desafios do grupo ({groupChallenges.length})</h3>
          <button
            type="button"
            className="btn btn-tonal btn-sm"
            onClick={() => setShowChallengeForm((v) => !v)}
          >
            <Plus size={16} />
            <span>Novo</span>
          </button>
        </div>

        {showChallengeForm && (
          <div className="stack-sm" style={{ paddingTop: 6, borderTop: '1px solid var(--border)' }}>
            <input
              className="input"
              placeholder="Nome do desafio (ex.: 15 treinos no mês)"
              value={newChallengeTitle}
              onChange={(e) => setNewChallengeTitle(e.target.value)}
            />
            <input
              className="input"
              type="number"
              inputMode="numeric"
              placeholder="Meta"
              value={newChallengeTarget}
              onChange={(e) => setNewChallengeTarget(e.target.value)}
            />
            <button
              type="button"
              className="btn btn-primary btn-sm"
              onClick={() => {
                if (!newChallengeTitle.trim()) return;
                void onCreateChallenge(
                  activeGroupId,
                  newChallengeTitle.trim(),
                  Math.max(1, Number.parseInt(newChallengeTarget, 10) || 12),
                ).then(() => {
                  setNewChallengeTitle('');
                  setShowChallengeForm(false);
                });
              }}
            >
              Criar desafio ({todayLocalDateIso()})
            </button>
          </div>
        )}

        {groupChallenges.map((ch) => (
          <div key={ch.id} style={{ padding: '6px 0', borderTop: '1px solid var(--border)' }}>
            <div style={{ fontWeight: 700 }}>{ch.title}</div>
            <div className="tiny muted">
              Meta: {ch.target_count} · {ch.start_date} até {ch.end_date}
            </div>
          </div>
        ))}
      </div>

      <div className="card stack-sm">
        <div className="row">
          <CalendarClock size={18} color="var(--primary)" />
          <h3 className="section-title">Chamar GymBro ({groupMeetups.length})</h3>
        </div>
        {groupMeetups.length === 0 ? (
          <p className="tiny muted" style={{ margin: 0 }}>Nenhum encontro marcado para este grupo.</p>
        ) : (
          groupMeetups.map((m) => {
            const myStatus = myRsvpMap.get(m.id);
            return (
              <div key={m.id} className="stack-sm" style={{ paddingTop: 8, borderTop: '1px solid var(--border)' }}>
                <div>
                  <div style={{ fontWeight: 700 }}>{m.title}</div>
                  <div className="tiny muted">
                    {m.scheduled_date} às {m.scheduled_time}
                    {m.location_note ? ` · ${m.location_note}` : ''}
                  </div>
                </div>
                <div className="row">
                  <button
                    type="button"
                    className={`chip${myStatus === 'going' ? ' active' : ''}`}
                    onClick={() => void onRespondMeetup(m.id, 'going')}
                  >
                    Vou
                  </button>
                  <button
                    type="button"
                    className={`chip${myStatus === 'declined' ? ' active' : ''}`}
                    onClick={() => void onRespondMeetup(m.id, 'declined')}
                  >
                    Não posso
                  </button>
                </div>
              </div>
            );
          })
        )}
      </div>
    </div>
  );
}
