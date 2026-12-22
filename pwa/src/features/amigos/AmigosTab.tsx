import { RefreshCw, WifiOff } from 'lucide-react';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { SupabaseRealtimeClient } from '../../data/remote/supabaseRealtimeClient';
import type {
  SocialSnapshot,
  SupabaseSocialClient,
  WorkoutSnapshot,
} from '../../data/remote/supabaseSocialClient';
import type { SupabaseRuntimeConfig } from '../../data/remote/supabaseConfig';
import { todayLocalDateIso } from '../../domain/calculators';
import type { AuthSessionRecord, GroupIconKey, MeetupRsvpStatus } from '../../domain/models';
import { CreateGroupModal } from './CreateGroupModal';
import { FriendsInvitesView } from './FriendsInvitesView';
import { GroupFeedView } from './GroupFeedView';
import { RankingsChallengesView } from './RankingsChallengesView';

interface AmigosTabProps {
  session: AuthSessionRecord;
  supabaseConfig: SupabaseRuntimeConfig;
  socialClient: SupabaseSocialClient;
  isOnline: boolean;
  onUnreadCountChange: (count: number) => void;
  onToast: (msg: string) => void;
}

type AmigosSubTab = 'feed' | 'ranking' | 'convites';

export function AmigosTab({
  session,
  supabaseConfig,
  socialClient,
  isOnline,
  onUnreadCountChange,
  onToast,
}: AmigosTabProps) {
  const [subTab, setSubTab] = useState<AmigosSubTab>('feed');
  const [social, setSocial] = useState<SocialSnapshot | null>(null);
  const [workout, setWorkout] = useState<WorkoutSnapshot | null>(null);
  const [selectedGroupId, setSelectedGroupId] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [showCreateGroup, setShowCreateGroup] = useState(false);

  const loadAll = useCallback(async () => {
    if (!isOnline) return;
    setLoading(true);
    setError(null);
    try {
      await socialClient.ensureProfile(session.displayName || undefined);
      const [sRes, wRes] = await Promise.all([
        socialClient.fetchSocialSnapshot(),
        socialClient.fetchWorkoutSnapshot(),
      ]);
      if (!sRes.ok) {
        setError(sRes.message);
        return;
      }
      if (!wRes.ok) {
        setError(wRes.message);
        return;
      }
      setSocial(sRes.data);
      setWorkout(wRes.data);
      const unread = sRes.data.notifications.filter((n) => !n.is_read).length;
      onUnreadCountChange(unread);
    } finally {
      setLoading(false);
    }
  }, [isOnline, socialClient, session.displayName, onUnreadCountChange]);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  useEffect(() => {
    if (!isOnline) return;
    const rt = new SupabaseRealtimeClient({
      onSocialEvent: () => void loadAll(),
    });
    rt.connect(supabaseConfig, session.accessToken);
    const onVis = () => {
      if (document.visibilityState === 'visible') void loadAll();
    };
    document.addEventListener('visibilitychange', onVis);
    return () => {
      document.removeEventListener('visibilitychange', onVis);
      rt.disconnect();
    };
  }, [isOnline, supabaseConfig, session.accessToken, loadAll]);

  const profilesById = useMemo(
    () => new Map((social?.profiles ?? []).map((p) => [p.user_id, p])),
    [social?.profiles],
  );
  const groupsById = useMemo(
    () => new Map((social?.groups ?? []).map((g) => [g.id, g])),
    [social?.groups],
  );
  const memberIdsByGroup = useMemo(() => {
    const map = new Map<string, Set<string>>();
    for (const m of social?.groupMembers ?? []) {
      const set = map.get(m.group_id) ?? new Set<string>();
      set.add(m.user_id);
      map.set(m.group_id, set);
    }
    return map;
  }, [social?.groupMembers]);

  const myProfile = profilesById.get(session.userId) ?? null;

  const handleCreateGroup = async (name: string, description: string, iconKey: GroupIconKey) => {
    const res = await socialClient.createGroup(name, description, iconKey);
    if (!res.ok) throw new Error(res.message);
    onToast(`Grupo "${res.data.name}" criado!`);
    setSelectedGroupId(res.data.id);
    await loadAll();
  };

  return (
    <div className="stack-md">
      <div className="row-between">
        <div className="segmented" role="tablist" style={{ flex: 1 }}>
          <button type="button" role="tab" aria-selected={subTab === 'feed'} className={subTab === 'feed' ? 'active' : ''} onClick={() => setSubTab('feed')}>
            Feed
          </button>
          <button type="button" role="tab" aria-selected={subTab === 'ranking'} className={subTab === 'ranking' ? 'active' : ''} onClick={() => setSubTab('ranking')}>
            Ranking
          </button>
          <button type="button" role="tab" aria-selected={subTab === 'convites'} className={subTab === 'convites' ? 'active' : ''} onClick={() => setSubTab('convites')}>
            Convites
          </button>
        </div>
        <button type="button" className="icon-btn" onClick={() => void loadAll()} disabled={loading || !isOnline} aria-label="Atualizar Amigos">
          <RefreshCw size={18} />
        </button>
      </div>

      {!isOnline && (
        <div className="card empty-state">
          <WifiOff size={24} />
          <p style={{ margin: 0 }}>Conecte-se à internet para atualizar o feed dos grupos e check-ins.</p>
        </div>
      )}

      {error && <div className="alert-box error">{error}</div>}
      {loading && !social && <p className="small muted">Carregando grupos e amigos...</p>}

      {social && workout && subTab === 'feed' && (
        <GroupFeedView
          groups={social.groups}
          selectedGroupId={selectedGroupId}
          onSelectGroup={setSelectedGroupId}
          profilesById={profilesById}
          memberIdsByGroup={memberIdsByGroup}
          checkins={workout.checkins}
          sharedResults={social.sharedResults}
          socialClient={socialClient}
        />
      )}

      {social && workout && subTab === 'ranking' && (
        <RankingsChallengesView
          currentUserId={session.userId}
          groups={social.groups}
          selectedGroupId={selectedGroupId}
          profilesById={profilesById}
          memberIdsByGroup={memberIdsByGroup}
          checkins={workout.checkins}
          challenges={workout.challenges}
          meetups={workout.meetups}
          rsvps={workout.meetupRsvps}
          onCreateChallenge={async (groupId, title, targetCount) => {
            const start = todayLocalDateIso();
            const endDate = new Date(Date.now() + 30 * 86_400_000);
            const res = await socialClient.createGroupChallenge({
              groupId,
              title,
              targetCount,
              countMode: 'unique_days',
              startDate: start,
              endDate: todayLocalDateIso(endDate),
            });
            if (!res.ok) onToast(res.message);
            else {
              onToast('Desafio criado!');
              await loadAll();
            }
          }}
          onRespondMeetup={async (meetupId: string, status: MeetupRsvpStatus) => {
            const res = await socialClient.respondWorkoutMeetup(meetupId, status);
            if (!res.ok) onToast(res.message);
            else {
              onToast('Resposta enviada!');
              await loadAll();
            }
          }}
          onSendNudge={async (groupId, targetUserId) => {
            const res = await socialClient.sendWorkoutNudge(groupId, targetUserId, todayLocalDateIso());
            if (!res.ok) onToast(res.message);
            else onToast('Cutucada amigável enviada!');
          }}
        />
      )}

      {social && subTab === 'convites' && (
        <FriendsInvitesView
          myProfile={myProfile}
          profilesById={profilesById}
          groupsById={groupsById}
          friendRequests={social.friendshipRequests}
          groupInvites={social.groupInvites}
          currentUserId={session.userId}
          onAddFriendByCode={async (code) => {
            const res = await socialClient.requestFriendByCode(code);
            if (!res.ok) onToast(res.message);
            else {
              onToast('Solicitação enviada!');
              await loadAll();
            }
          }}
          onInviteByEmail={async (email) => {
            const res = await socialClient.requestOrInviteByEmail(email);
            if (!res.ok) onToast(res.message);
            else onToast(`Convite registrado para ${res.data.masked_email}`);
          }}
          onRespondFriendRequest={async (reqId, accept) => {
            const res = await socialClient.respondFriendRequest(reqId, accept);
            if (!res.ok) onToast(res.message);
            else {
              onToast(accept ? 'Amizade aceita!' : 'Solicitação recusada.');
              await loadAll();
            }
          }}
          onJoinGroupByCode={async (code) => {
            const res = await socialClient.joinGroupByCode(code);
            if (!res.ok) onToast(res.message);
            else {
              onToast(`Você entrou em "${res.data.name}"!`);
              setSelectedGroupId(res.data.id);
              await loadAll();
            }
          }}
          onRespondGroupInvite={async (invId, accept) => {
            const res = await socialClient.respondGroupInvite(invId, accept);
            if (!res.ok) onToast(res.message);
            else {
              onToast(accept ? 'Você entrou no grupo!' : 'Convite recusado.');
              await loadAll();
            }
          }}
          onOpenCreateGroup={() => setShowCreateGroup(true)}
          onToast={onToast}
        />
      )}

      {showCreateGroup && (
        <CreateGroupModal onClose={() => setShowCreateGroup(false)} onCreate={handleCreateGroup} />
      )}
    </div>
  );
}
