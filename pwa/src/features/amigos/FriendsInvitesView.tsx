import { Check, Copy, Plus, UserPlus, Users, X } from 'lucide-react';
import { useState } from 'react';
import type {
  FriendshipRequestDto,
  GroupDto,
  GroupInviteDto,
  SocialProfileDto,
} from '../../data/remote/supabaseSocialClient';

interface FriendsInvitesViewProps {
  myProfile: SocialProfileDto | null;
  profilesById: Map<string, SocialProfileDto>;
  groupsById: Map<string, GroupDto>;
  friendRequests: FriendshipRequestDto[];
  groupInvites: GroupInviteDto[];
  currentUserId: string;
  onAddFriendByCode: (code: string) => Promise<void>;
  onInviteByEmail: (email: string) => Promise<void>;
  onRespondFriendRequest: (requestId: string, accept: boolean) => Promise<void>;
  onJoinGroupByCode: (code: string) => Promise<void>;
  onRespondGroupInvite: (inviteId: string, accept: boolean) => Promise<void>;
  onOpenCreateGroup: () => void;
  onToast: (msg: string) => void;
}

export function FriendsInvitesView({
  myProfile,
  profilesById,
  groupsById,
  friendRequests,
  groupInvites,
  currentUserId,
  onAddFriendByCode,
  onInviteByEmail,
  onRespondFriendRequest,
  onJoinGroupByCode,
  onRespondGroupInvite,
  onOpenCreateGroup,
  onToast,
}: FriendsInvitesViewProps) {
  const [friendCode, setFriendCode] = useState('');
  const [friendEmail, setFriendEmail] = useState('');
  const [groupCode, setGroupCode] = useState('');

  const incomingFriendRequests = friendRequests.filter((r) => r.receiver_id === currentUserId);
  const incomingGroupInvites = groupInvites.filter((i) => i.invitee_id === currentUserId);

  return (
    <div className="stack-md">
      {myProfile?.invite_code && (
        <div className="card row-between">
          <div>
            <div className="tiny muted">Seu código de amizade</div>
            <div style={{ fontWeight: 900, fontSize: 18, letterSpacing: '0.06em' }}>{myProfile.invite_code}</div>
          </div>
          <button
            type="button"
            className="btn btn-tonal btn-sm"
            onClick={() => {
              void navigator.clipboard
                ?.writeText(myProfile.invite_code)
                .then(() => onToast('Código copiado!'))
                .catch(() => onToast('Copie o código acima.'));
            }}
          >
            <Copy size={16} />
            <span>Copiar</span>
          </button>
        </div>
      )}

      <div className="card stack-sm">
        <div className="row-between">
          <div className="row">
            <Users size={18} color="var(--primary)" />
            <h3 className="section-title">Grupos</h3>
          </div>
          <button type="button" className="btn btn-primary btn-sm" onClick={onOpenCreateGroup}>
            <Plus size={16} />
            <span>Criar grupo</span>
          </button>
        </div>
        <div className="row">
          <input
            className="input"
            placeholder="Código do grupo"
            value={groupCode}
            onChange={(e) => setGroupCode(e.target.value)}
          />
          <button
            type="button"
            className="btn btn-tonal"
            onClick={() => {
              if (!groupCode.trim()) return;
              void onJoinGroupByCode(groupCode.trim()).then(() => setGroupCode(''));
            }}
          >
            Entrar
          </button>
        </div>
      </div>

      <div className="card stack-sm">
        <div className="row">
          <UserPlus size={18} color="var(--primary)" />
          <h3 className="section-title">Adicionar amigo</h3>
        </div>
        <div className="row">
          <input
            className="input"
            placeholder="Código de convite do amigo"
            value={friendCode}
            onChange={(e) => setFriendCode(e.target.value)}
          />
          <button
            type="button"
            className="btn btn-tonal"
            onClick={() => {
              if (!friendCode.trim()) return;
              void onAddFriendByCode(friendCode.trim()).then(() => setFriendCode(''));
            }}
          >
            Enviar
          </button>
        </div>
        <div className="row">
          <input
            className="input"
            type="email"
            placeholder="Ou convidar por e-mail"
            value={friendEmail}
            onChange={(e) => setFriendEmail(e.target.value)}
          />
          <button
            type="button"
            className="btn btn-outline"
            onClick={() => {
              if (!friendEmail.trim()) return;
              void onInviteByEmail(friendEmail.trim()).then(() => setFriendEmail(''));
            }}
          >
            Convidar
          </button>
        </div>
      </div>

      {incomingFriendRequests.length > 0 && (
        <div className="card stack-sm">
          <h3 className="section-title">Solicitações de amizade ({incomingFriendRequests.length})</h3>
          {incomingFriendRequests.map((req) => (
            <div key={req.id} className="row-between">
              <span style={{ fontWeight: 700 }}>{profilesById.get(req.sender_id)?.display_name ?? 'Usuário'}</span>
              <div className="row" style={{ gap: 4 }}>
                <button
                  type="button"
                  className="btn btn-primary btn-sm"
                  aria-label="Aceitar solicitação"
                  onClick={() => void onRespondFriendRequest(req.id, true)}
                >
                  <Check size={16} />
                </button>
                <button
                  type="button"
                  className="btn btn-outline btn-sm"
                  aria-label="Recusar solicitação"
                  onClick={() => void onRespondFriendRequest(req.id, false)}
                >
                  <X size={16} />
                </button>
              </div>
            </div>
          ))}
        </div>
      )}

      {incomingGroupInvites.length > 0 && (
        <div className="card stack-sm">
          <h3 className="section-title">Convites de grupo ({incomingGroupInvites.length})</h3>
          {incomingGroupInvites.map((inv) => (
            <div key={inv.id} className="row-between">
              <div>
                <div style={{ fontWeight: 700 }}>{groupsById.get(inv.group_id)?.name ?? 'Grupo'}</div>
                <div className="tiny muted">Por {profilesById.get(inv.inviter_id)?.display_name ?? 'amigo'}</div>
              </div>
              <div className="row" style={{ gap: 4 }}>
                <button
                  type="button"
                  className="btn btn-primary btn-sm"
                  onClick={() => void onRespondGroupInvite(inv.id, true)}
                >
                  Entrar
                </button>
                <button
                  type="button"
                  className="btn btn-outline btn-sm"
                  onClick={() => void onRespondGroupInvite(inv.id, false)}
                >
                  Recusar
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
