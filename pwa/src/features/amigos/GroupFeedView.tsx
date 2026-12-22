import { Flame, Utensils, Dumbbell } from 'lucide-react';
import { useEffect, useState } from 'react';
import type {
  GroupDto,
  SharedResultDto,
  SocialProfileDto,
  SupabaseSocialClient,
  WorkoutCheckinDto,
} from '../../data/remote/supabaseSocialClient';
import { GROUP_ICON_OPTIONS, WORKOUT_CATEGORY_LABELS } from '../../domain/models';

interface GroupFeedViewProps {
  groups: GroupDto[];
  selectedGroupId: string | null;
  onSelectGroup: (groupId: string) => void;
  profilesById: Map<string, SocialProfileDto>;
  memberIdsByGroup: Map<string, Set<string>>;
  checkins: WorkoutCheckinDto[];
  sharedResults: SharedResultDto[];
  socialClient: SupabaseSocialClient;
}

function CheckinRemotePhoto({ path, socialClient }: { path: string; socialClient: SupabaseSocialClient }) {
  const [url, setUrl] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    let created: string | null = null;
    if (!path) return;
    void socialClient.downloadCheckinPhoto(path).then((res) => {
      if (!active || !res.ok) return;
      created = URL.createObjectURL(res.data);
      setUrl(created);
    });
    return () => {
      active = false;
      if (created) URL.revokeObjectURL(created);
    };
  }, [path, socialClient]);

  if (!url) return null;
  return (
    <img
      src={url}
      alt="Foto do check-in"
      style={{ width: '100%', maxHeight: 280, objectFit: 'cover', borderRadius: 12, display: 'block' }}
    />
  );
}

export function GroupFeedView({
  groups,
  selectedGroupId,
  onSelectGroup,
  profilesById,
  memberIdsByGroup,
  checkins,
  sharedResults,
  socialClient,
}: GroupFeedViewProps) {
  if (groups.length === 0) {
    return (
      <div className="card empty-state">
        <p style={{ margin: 0 }}>
          Você ainda não participa de nenhum grupo. Crie um grupo ou entre com código na aba <strong>Convites</strong> — os grupos do Abacatudo Receitas aparecem aqui automaticamente.
        </p>
      </div>
    );
  }

  const activeId = selectedGroupId && groups.some((g) => g.id === selectedGroupId) ? selectedGroupId : groups[0].id;
  const activeGroup = groups.find((g) => g.id === activeId)!;
  const members = memberIdsByGroup.get(activeId) ?? new Set<string>();

  const groupCheckins = checkins
    .filter((c) => c.group_ids?.includes(activeId) || members.has(c.user_id))
    .slice(0, 30);

  const groupMeals = sharedResults
    .filter((r) => members.has(r.user_id))
    .slice(0, 20);

  const iconEmoji = (key: string) => GROUP_ICON_OPTIONS.find((o) => o.key === key)?.emoji ?? '🥑';

  return (
    <div className="stack-md">
      <div className="chip-strip">
        {groups.map((g) => (
          <button
            key={g.id}
            type="button"
            className={`chip${g.id === activeId ? ' active' : ''}`}
            onClick={() => onSelectGroup(g.id)}
          >
            <span>{iconEmoji(g.icon_key)}</span>
            <span>{g.name}</span>
          </button>
        ))}
      </div>

      <div className="card row-between">
        <div>
          <div style={{ fontWeight: 800 }}>
            {iconEmoji(activeGroup.icon_key)} {activeGroup.name}
          </div>
          {activeGroup.description && <div className="tiny muted">{activeGroup.description}</div>}
        </div>
        {activeGroup.invite_code && (
          <span className="badge badge-primary" title="Código do grupo">
            {activeGroup.invite_code}
          </span>
        )}
      </div>

      <div className="row">
        <Dumbbell size={18} color="var(--primary)" />
        <h3 className="section-title">Check-ins de treino</h3>
      </div>

      {groupCheckins.length === 0 ? (
        <div className="card empty-state">
          <p style={{ margin: 0 }}>Nenhum check-in publicado neste grupo ainda.</p>
        </div>
      ) : (
        <div className="stack-sm">
          {groupCheckins.map((c) => {
            const author = profilesById.get(c.user_id);
            const details = c.workout_details_json as { title?: string; total_volume_kg?: number } | null;
            return (
              <div key={c.id} className="card stack-sm">
                <div className="row-between">
                  <div>
                    <div style={{ fontWeight: 800 }}>{author?.display_name ?? 'Atleta'}</div>
                    <div className="tiny muted">
                      {c.workout_date} · {WORKOUT_CATEGORY_LABELS[c.category] ?? c.category}
                      {c.duration_min ? ` · ${c.duration_min} min` : ''}
                    </div>
                  </div>
                  {details?.total_volume_kg ? (
                    <span className="badge badge-primary">{Math.round(details.total_volume_kg)} kg</span>
                  ) : null}
                </div>
                {c.caption && <div className="small">{c.caption}</div>}
                {c.photo_path && <CheckinRemotePhoto path={c.photo_path} socialClient={socialClient} />}
              </div>
            );
          })}
        </div>
      )}

      <div className="row">
        <Utensils size={18} color="var(--primary)" />
        <h3 className="section-title">Nutrição dos amigos (Abacatudo Receitas)</h3>
      </div>

      {groupMeals.length === 0 ? (
        <div className="card empty-state">
          <p style={{ margin: 0 }}>Sem registros nutricionais compartilhados recentemente.</p>
        </div>
      ) : (
        <div className="stack-sm">
          {groupMeals.map((r) => {
            const author = profilesById.get(r.user_id);
            return (
              <div key={`${r.user_id}_${r.result_date}`} className="card stack-sm">
                <div className="row-between">
                  <div>
                    <div style={{ fontWeight: 700 }}>{author?.display_name ?? 'Amigo'}</div>
                    <div className="tiny muted">{r.result_date}</div>
                  </div>
                  {r.kcal_consumed !== null && (
                    <span className="badge badge-primary">
                      <Flame size={12} /> {r.kcal_consumed}
                      {r.calorie_goal ? `/${r.calorie_goal}` : ''} kcal
                    </span>
                  )}
                </div>
                <div className="row-wrap tiny muted">
                  {r.protein_consumed_g !== null && <span>Prot: {Math.round(r.protein_consumed_g)}g</span>}
                  {r.carbs_consumed_g !== null && <span>Carb: {Math.round(r.carbs_consumed_g)}g</span>}
                  {r.fat_consumed_g !== null && <span>Gord: {Math.round(r.fat_consumed_g)}g</span>}
                  {r.water_consumed_ml !== null && <span>Água: {r.water_consumed_ml}ml</span>}
                </div>
                {Array.isArray(r.meals_json) && r.meals_json.length > 0 && (
                  <div className="tiny muted" style={{ borderTop: '1px solid var(--border)', paddingTop: 6 }}>
                    {r.meals_json.slice(0, 4).map((m, i) => (
                      <div key={i}>
                        • {m.title}
                        {m.kcal ? ` (${m.kcal} kcal)` : ''}
                      </div>
                    ))}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
