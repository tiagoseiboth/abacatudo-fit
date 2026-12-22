import type {
  ChallengeCountMode,
  GroupIconKey,
  GroupRole,
  MeetupRsvpStatus,
  WorkoutCategory,
  WorkoutPhotoSource,
} from '../../domain/models';
import type { RemoteResult, SupabaseAuthClient } from './supabaseAuthClient';

export interface SocialProfileDto {
  user_id: string;
  display_name: string;
  avatar_url: string | null;
  activity_status: string;
  invite_code: string;
  share_results_enabled: boolean;
  share_calories: boolean;
  share_macros: boolean;
  share_water: boolean;
  share_body_metrics: boolean;
  share_activity_status: boolean;
  share_meals?: boolean;
  last_active_at: string;
  updated_at: string;
}

export interface GroupDto {
  id: string;
  name: string;
  description: string;
  icon_key: string;
  image_url: string | null;
  invite_code: string;
  is_private: boolean;
  created_by: string;
  created_at: string;
  updated_at: string;
}

export interface GroupMemberDto {
  group_id: string;
  user_id: string;
  role: GroupRole;
  joined_at: string;
}

export interface GroupInviteDto {
  id: string;
  group_id: string;
  inviter_id: string;
  invitee_id: string;
  status: string;
  created_at: string;
}

export interface FriendshipDto {
  id: string;
  user_low_id: string;
  user_high_id: string;
  created_at: string;
}

export interface FriendshipRequestDto {
  id: string;
  sender_id: string;
  receiver_id: string;
  source: string;
  status: string;
  created_at: string;
}

export interface SharedMealItemDto {
  meal_type: string;
  entry_type?: string;
  title: string;
  quantity_label?: string;
  kcal?: number | null;
  protein_g?: number | null;
  carbs_g?: number | null;
  fat_g?: number | null;
  fiber_g?: number | null;
}

export interface SharedResultDto {
  user_id: string;
  result_date: string;
  kcal_consumed: number | null;
  calorie_goal: number | null;
  calorie_goal_met: boolean | null;
  protein_consumed_g: number | null;
  protein_goal_g: number | null;
  carbs_consumed_g: number | null;
  fat_consumed_g: number | null;
  water_consumed_ml: number | null;
  water_goal_ml: number | null;
  meal_entry_count: number;
  adherence_percent: number | null;
  goals_met_count: number;
  goals_evaluated_count: number;
  meals_json?: SharedMealItemDto[] | null;
  updated_at: string;
}

export interface NotificationDto {
  id: string;
  type: string;
  actor_id: string | null;
  group_id: string | null;
  title: string;
  body: string;
  is_read: boolean;
  created_at: string;
}

export interface WorkoutCheckinDto {
  id: string;
  user_id: string;
  workout_date: string;
  category: WorkoutCategory;
  duration_min: number | null;
  caption: string;
  photo_path: string;
  photo_source: WorkoutPhotoSource;
  exif_taken_at: string | null;
  is_retroactive: boolean;
  workout_details_json: Record<string, unknown> | null;
  created_at: string;
  updated_at: string;
  group_ids?: string[];
}

export interface WorkoutCheckinGroupDto {
  checkin_id: string;
  group_id: string;
  created_at: string;
}

export interface GroupChallengeDto {
  id: string;
  group_id: string;
  created_by: string;
  title: string;
  target_count: number;
  count_mode: ChallengeCountMode;
  start_date: string;
  end_date: string;
  status: string;
  created_at: string;
}

export interface WorkoutMeetupDto {
  id: string;
  group_id: string;
  creator_id: string;
  title: string;
  scheduled_date: string;
  scheduled_time: string;
  location_note: string;
  created_at: string;
}

export interface WorkoutMeetupRsvpDto {
  meetup_id: string;
  user_id: string;
  status: MeetupRsvpStatus;
  responded_at: string;
}

export interface WorkoutNudgeDto {
  sender_id: string;
  target_user_id: string;
  group_id: string;
  nudge_date: string;
  created_at: string;
}

export interface InviteCodePreviewDto {
  user_id: string;
  display_name: string;
  avatar_url: string | null;
  activity_status: string;
  relationship_state: string;
}

export interface SocialSnapshot {
  profiles: SocialProfileDto[];
  friendships: FriendshipDto[];
  friendshipRequests: FriendshipRequestDto[];
  groups: GroupDto[];
  groupMembers: GroupMemberDto[];
  groupInvites: GroupInviteDto[];
  sharedResults: SharedResultDto[];
  notifications: NotificationDto[];
}

export interface WorkoutSnapshot {
  checkins: WorkoutCheckinDto[];
  checkinGroups: WorkoutCheckinGroupDto[];
  challenges: GroupChallengeDto[];
  meetups: WorkoutMeetupDto[];
  meetupRsvps: WorkoutMeetupRsvpDto[];
  nudges: WorkoutNudgeDto[];
}

export class SupabaseSocialClient {
  private readonly auth: SupabaseAuthClient;

  constructor(auth: SupabaseAuthClient) {
    this.auth = auth;
  }

  private async getWithColumnFallback<T>(primaryPath: string, fallbackPath: string, columnName: string): Promise<RemoteResult<T>> {
    const first = await this.auth.authenticatedJson<T>(primaryPath);
    if (first.ok) return first;
    if (first.rawBody?.includes(columnName) || first.message.includes(columnName)) {
      return this.auth.authenticatedJson<T>(fallbackPath);
    }
    return first;
  }

  async ensureProfile(displayName?: string): Promise<RemoteResult<SocialProfileDto>> {
    return this.auth.authenticatedJson<SocialProfileDto>('/rest/v1/rpc/ensure_my_profile', {
      method: 'POST',
      body: JSON.stringify({ p_display_name: displayName ?? null }),
    });
  }

  async fetchSocialSnapshot(): Promise<RemoteResult<SocialSnapshot>> {
    const [
      profilesRes,
      friendshipsRes,
      requestsRes,
      groupsRes,
      membersRes,
      groupInvitesRes,
      resultsRes,
      notificationsRes,
    ] = await Promise.all([
      this.getWithColumnFallback<SocialProfileDto[]>(
        '/rest/v1/social_profiles?select=user_id,display_name,avatar_url,activity_status,invite_code,share_results_enabled,share_calories,share_macros,share_water,share_body_metrics,share_activity_status,notification_prefs,last_active_at,updated_at,share_meals',
        '/rest/v1/social_profiles?select=user_id,display_name,avatar_url,activity_status,invite_code,share_results_enabled,share_calories,share_macros,share_water,share_body_metrics,share_activity_status,notification_prefs,last_active_at,updated_at',
        'share_meals',
      ),
      this.auth.authenticatedJson<FriendshipDto[]>('/rest/v1/friendships?select=id,user_low_id,user_high_id,created_at'),
      this.auth.authenticatedJson<FriendshipRequestDto[]>(
        '/rest/v1/friendship_requests?select=id,sender_id,receiver_id,source,status,created_at&status=eq.pending',
      ),
      this.auth.authenticatedJson<GroupDto[]>(
        '/rest/v1/groups?select=id,name,description,icon_key,image_url,invite_code,is_private,created_by,created_at,updated_at',
      ),
      this.auth.authenticatedJson<GroupMemberDto[]>('/rest/v1/group_members?select=group_id,user_id,role,joined_at'),
      this.auth.authenticatedJson<GroupInviteDto[]>(
        '/rest/v1/group_invites?select=id,group_id,inviter_id,invitee_id,status,created_at&status=eq.pending',
      ),
      this.getWithColumnFallback<SharedResultDto[]>(
        '/rest/v1/shared_results?select=user_id,result_date,kcal_consumed,calorie_goal,calorie_goal_met,protein_consumed_g,protein_goal_g,protein_goal_met,carbs_consumed_g,fat_consumed_g,fiber_consumed_g,water_consumed_ml,water_goal_ml,water_goal_met,meal_entry_count,weight_delta_kg,body_fat_percent,adherence_percent,goals_met_count,goals_evaluated_count,updated_at,meals_json&order=result_date.desc&limit=500',
        '/rest/v1/shared_results?select=user_id,result_date,kcal_consumed,calorie_goal,calorie_goal_met,protein_consumed_g,protein_goal_g,protein_goal_met,carbs_consumed_g,fat_consumed_g,fiber_consumed_g,water_consumed_ml,water_goal_ml,water_goal_met,meal_entry_count,weight_delta_kg,body_fat_percent,adherence_percent,goals_met_count,goals_evaluated_count,updated_at&order=result_date.desc&limit=500',
        'meals_json',
      ),
      this.auth.authenticatedJson<NotificationDto[]>(
        '/rest/v1/notifications?select=id,type,actor_id,group_id,title,body,is_read,created_at&order=created_at.desc&limit=100',
      ),
    ]);

    const firstErr = [
      profilesRes,
      friendshipsRes,
      requestsRes,
      groupsRes,
      membersRes,
      groupInvitesRes,
      resultsRes,
      notificationsRes,
    ].find((r) => !r.ok);
    if (firstErr && !firstErr.ok) return firstErr;

    return {
      ok: true,
      data: {
        profiles: profilesRes.ok ? profilesRes.data : [],
        friendships: friendshipsRes.ok ? friendshipsRes.data : [],
        friendshipRequests: requestsRes.ok ? requestsRes.data : [],
        groups: groupsRes.ok ? groupsRes.data : [],
        groupMembers: membersRes.ok ? membersRes.data : [],
        groupInvites: groupInvitesRes.ok ? groupInvitesRes.data : [],
        sharedResults: resultsRes.ok ? resultsRes.data : [],
        notifications: notificationsRes.ok ? notificationsRes.data : [],
      },
    };
  }

  async fetchWorkoutSnapshot(): Promise<RemoteResult<WorkoutSnapshot>> {
    const [checkinsRes, checkinGroupsRes, challengesRes, meetupsRes, rsvpsRes, nudgesRes] = await Promise.all([
      this.auth.authenticatedJson<WorkoutCheckinDto[]>(
        '/rest/v1/workout_checkins?select=*&order=workout_date.desc,created_at.desc&limit=500',
      ),
      this.auth.authenticatedJson<WorkoutCheckinGroupDto[]>('/rest/v1/workout_checkin_groups?select=*'),
      this.auth.authenticatedJson<GroupChallengeDto[]>('/rest/v1/group_challenges?select=*&order=created_at.desc'),
      this.auth.authenticatedJson<WorkoutMeetupDto[]>(
        '/rest/v1/workout_meetups?select=*&order=scheduled_date.asc,scheduled_time.asc',
      ),
      this.auth.authenticatedJson<WorkoutMeetupRsvpDto[]>('/rest/v1/workout_meetup_rsvps?select=*'),
      this.auth.authenticatedJson<WorkoutNudgeDto[]>(
        '/rest/v1/workout_nudges?select=*&order=nudge_date.desc&limit=200',
      ),
    ]);

    const firstErr = [checkinsRes, checkinGroupsRes, challengesRes, meetupsRes, rsvpsRes, nudgesRes].find(
      (r) => !r.ok,
    );
    if (firstErr && !firstErr.ok) return firstErr;

    const checkinGroups = checkinGroupsRes.ok ? checkinGroupsRes.data : [];
    const groupsByCheckin = new Map<string, string[]>();
    for (const cg of checkinGroups) {
      const list = groupsByCheckin.get(cg.checkin_id) ?? [];
      list.push(cg.group_id);
      groupsByCheckin.set(cg.checkin_id, list);
    }

    const checkins = (checkinsRes.ok ? checkinsRes.data : []).map((c) => ({
      ...c,
      group_ids: groupsByCheckin.get(c.id) ?? [],
    }));

    return {
      ok: true,
      data: {
        checkins,
        checkinGroups,
        challenges: challengesRes.ok ? challengesRes.data : [],
        meetups: meetupsRes.ok ? meetupsRes.data : [],
        meetupRsvps: rsvpsRes.ok ? rsvpsRes.data : [],
        nudges: nudgesRes.ok ? nudgesRes.data : [],
      },
    };
  }

  async fetchGroupsMinimal(): Promise<RemoteResult<GroupDto[]>> {
    const [groupsRes, membersRes] = await Promise.all([
      this.auth.authenticatedJson<GroupDto[]>('/rest/v1/groups?select=id,name,icon_key&order=name.asc'),
      this.auth.authenticatedJson<Array<{ group_id: string }>>('/rest/v1/group_members?select=group_id'),
    ]);
    if (!groupsRes.ok) return groupsRes;
    if (!membersRes.ok) return membersRes;
    const memberIds = new Set(membersRes.data.map((m) => m.group_id));
    return { ok: true, data: groupsRes.data.filter((g) => memberIds.has(g.id)) };
  }

  async uploadCheckinPhoto(storagePath: string, blob: Blob): Promise<RemoteResult<string>> {
    const clean = storagePath.replace(/^\/+/, '');
    const res = await this.auth.authenticatedBinary(
      `/storage/v1/object/checkin-photos/${clean}`,
      blob,
      'image/jpeg',
      { 'x-upsert': 'true' },
    );
    if (!res.ok) return res;
    return { ok: true, data: clean };
  }

  async downloadCheckinPhoto(storagePath: string): Promise<RemoteResult<Blob>> {
    const clean = storagePath.replace(/^\/+/, '');
    return this.auth.authenticatedGetBytes(`/storage/v1/object/checkin-photos/${clean}`);
  }

  async createWorkoutCheckin(params: {
    id: string;
    workoutDate: string;
    category: WorkoutCategory;
    durationMin: number | null;
    caption: string;
    photoPath: string;
    photoSource: WorkoutPhotoSource;
    exifTakenAtIso: string | null;
    isRetroactive: boolean;
    groupIds: string[];
    workoutDetails?: Record<string, unknown> | null;
  }): Promise<RemoteResult<{ checkinId: string; usedLegacyFallback: boolean }>> {
    const uniqueGroups = Array.from(new Set(params.groupIds));
    const baseBody = {
      p_id: params.id,
      p_workout_date: params.workoutDate,
      p_category: params.category,
      p_duration_min: params.durationMin,
      p_caption: params.caption.trim().slice(0, 240),
      p_photo_path: params.photoPath.replace(/^\/+/, ''),
      p_photo_source: params.photoSource,
      p_exif_taken_at: params.exifTakenAtIso?.trim() || null,
      p_is_retroactive: params.isRetroactive,
      p_group_ids: uniqueGroups,
    };

    const res11 = await this.auth.authenticatedJson<unknown>('/rest/v1/rpc/create_workout_checkin', {
      method: 'POST',
      body: JSON.stringify({ ...baseBody, p_workout_details: params.workoutDetails ?? null }),
    });
    if (res11.ok) {
      return { ok: true, data: { checkinId: params.id, usedLegacyFallback: false } };
    }
    if (res11.kind === 'NOT_FOUND') {
      const res10 = await this.auth.authenticatedJson<unknown>('/rest/v1/rpc/create_workout_checkin', {
        method: 'POST',
        body: JSON.stringify(baseBody),
      });
      if (res10.ok) {
        return { ok: true, data: { checkinId: params.id, usedLegacyFallback: true } };
      }
      return res10;
    }
    return res11;
  }

  async deleteWorkoutCheckin(checkinId: string): Promise<RemoteResult<void>> {
    const res = await this.auth.authenticatedJson<unknown>('/rest/v1/rpc/delete_workout_checkin', {
      method: 'POST',
      body: JSON.stringify({ p_checkin_id: checkinId }),
    });
    return res.ok ? { ok: true, data: undefined } : res;
  }

  async previewInviteCode(code: string): Promise<RemoteResult<InviteCodePreviewDto>> {
    return this.auth.authenticatedJson<InviteCodePreviewDto>('/rest/v1/rpc/preview_invite_code', {
      method: 'POST',
      body: JSON.stringify({ p_code: code.trim() }),
    });
  }

  async requestFriendByCode(code: string): Promise<RemoteResult<{ status: string }>> {
    return this.auth.authenticatedJson<{ status: string }>('/rest/v1/rpc/request_friend_by_code', {
      method: 'POST',
      body: JSON.stringify({ p_code: code.trim() }),
    });
  }

  async requestOrInviteByEmail(email: string): Promise<RemoteResult<{ outcome: string; masked_email: string }>> {
    return this.auth.authenticatedJson<{ outcome: string; masked_email: string }>(
      '/rest/v1/rpc/request_or_invite_by_email',
      {
        method: 'POST',
        body: JSON.stringify({ p_email: email.trim().toLowerCase() }),
      },
    );
  }

  async respondFriendRequest(requestId: string, accept: boolean): Promise<RemoteResult<void>> {
    const res = await this.auth.authenticatedJson<unknown>('/rest/v1/rpc/respond_friend_request', {
      method: 'POST',
      body: JSON.stringify({ p_request_id: requestId, p_accept: accept }),
    });
    return res.ok ? { ok: true, data: undefined } : res;
  }

  async createGroup(name: string, description: string, iconKey: GroupIconKey): Promise<RemoteResult<GroupDto>> {
    return this.auth.authenticatedJson<GroupDto>('/rest/v1/rpc/create_group', {
      method: 'POST',
      body: JSON.stringify({
        p_name: name.trim(),
        p_description: description.trim(),
        p_icon_key: iconKey,
        p_image_url: null,
      }),
    });
  }

  async joinGroupByCode(code: string): Promise<RemoteResult<GroupDto>> {
    return this.auth.authenticatedJson<GroupDto>('/rest/v1/rpc/join_group_by_code', {
      method: 'POST',
      body: JSON.stringify({ p_code: code.trim() }),
    });
  }

  async inviteFriendToGroup(groupId: string, friendUserId: string): Promise<RemoteResult<void>> {
    const res = await this.auth.authenticatedJson<unknown>('/rest/v1/rpc/invite_friend_to_group', {
      method: 'POST',
      body: JSON.stringify({ p_group_id: groupId, p_friend_user_id: friendUserId }),
    });
    return res.ok ? { ok: true, data: undefined } : res;
  }

  async respondGroupInvite(inviteId: string, accept: boolean): Promise<RemoteResult<void>> {
    const res = await this.auth.authenticatedJson<unknown>('/rest/v1/rpc/respond_group_invite', {
      method: 'POST',
      body: JSON.stringify({ p_invite_id: inviteId, p_accept: accept }),
    });
    return res.ok ? { ok: true, data: undefined } : res;
  }

  async markNotificationsRead(notificationIds: string[] | null = null): Promise<RemoteResult<void>> {
    const res = await this.auth.authenticatedJson<unknown>('/rest/v1/rpc/mark_notifications_read', {
      method: 'POST',
      body: JSON.stringify({ p_notification_ids: notificationIds }),
    });
    return res.ok ? { ok: true, data: undefined } : res;
  }

  async createGroupChallenge(params: {
    groupId: string;
    title: string;
    targetCount: number;
    countMode: ChallengeCountMode;
    startDate: string;
    endDate: string;
  }): Promise<RemoteResult<GroupChallengeDto>> {
    return this.auth.authenticatedJson<GroupChallengeDto>('/rest/v1/rpc/create_group_challenge', {
      method: 'POST',
      body: JSON.stringify({
        p_group_id: params.groupId,
        p_title: params.title.trim(),
        p_target_count: params.targetCount,
        p_count_mode: params.countMode,
        p_start_date: params.startDate,
        p_end_date: params.endDate,
      }),
    });
  }

  async createWorkoutMeetup(params: {
    groupId: string;
    title: string;
    scheduledDate: string;
    scheduledTime: string;
    locationNote: string;
    inviteeIds: string[];
  }): Promise<RemoteResult<WorkoutMeetupDto>> {
    return this.auth.authenticatedJson<WorkoutMeetupDto>('/rest/v1/rpc/create_workout_meetup', {
      method: 'POST',
      body: JSON.stringify({
        p_group_id: params.groupId,
        p_title: params.title.trim(),
        p_scheduled_date: params.scheduledDate,
        p_scheduled_time: params.scheduledTime.trim(),
        p_location_note: params.locationNote.trim().slice(0, 120),
        p_invitee_ids: Array.from(new Set(params.inviteeIds)),
      }),
    });
  }

  async respondWorkoutMeetup(meetupId: string, status: MeetupRsvpStatus): Promise<RemoteResult<void>> {
    const res = await this.auth.authenticatedJson<unknown>('/rest/v1/rpc/respond_workout_meetup', {
      method: 'POST',
      body: JSON.stringify({ p_meetup_id: meetupId, p_status: status }),
    });
    return res.ok ? { ok: true, data: undefined } : res;
  }

  async sendWorkoutNudge(groupId: string, targetUserId: string, nudgeDate: string): Promise<RemoteResult<void>> {
    const res = await this.auth.authenticatedJson<unknown>('/rest/v1/rpc/send_workout_nudge', {
      method: 'POST',
      body: JSON.stringify({
        p_group_id: groupId,
        p_target_user_id: targetUserId,
        p_nudge_date: nudgeDate,
      }),
    });
    return res.ok ? { ok: true, data: undefined } : res;
  }
}
