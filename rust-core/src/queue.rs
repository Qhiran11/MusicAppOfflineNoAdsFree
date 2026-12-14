// ============================================================================
// QPulse Music — Rust Core Engine (Deterministic Playback Queue State Machine)
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

use rand::seq::SliceRandom;
use rand::thread_rng;

use crate::models::RepeatMode;

/// Manages playback queue order, reversible Fisher-Yates shuffle, repeat semantics,
/// reordering, play-next injection, and restart recovery.
#[derive(Debug, Clone)]
pub struct QueueManager {
    /// Active playback sequence (either original order or shuffled order).
    active_ids: Vec<i64>,
    /// Preserved unshuffled sequence so disabling shuffle restores exact original order.
    original_ids: Vec<i64>,
    /// Index into `active_ids` (-1 when queue is empty).
    current_index: i32,
    shuffle_enabled: bool,
    repeat_mode: RepeatMode,
    saved_position_ms: i64,
    source_label: String,
}

impl Default for QueueManager {
    fn default() -> Self {
        Self {
            active_ids: Vec::new(),
            original_ids: Vec::new(),
            current_index: -1,
            shuffle_enabled: false,
            repeat_mode: RepeatMode::Off,
            saved_position_ms: 0,
            source_label: "Pustaka Musik".to_string(),
        }
    }
}

impl QueueManager {
    pub fn restore(
        ids: Vec<i64>,
        current_index: i32,
        shuffle_enabled: bool,
        repeat_mode: RepeatMode,
        saved_position_ms: i64,
        source_label: String,
    ) -> Self {
        let clamped_idx = if ids.is_empty() {
            -1
        } else {
            current_index.clamp(0, (ids.len() as i32) - 1)
        };
        Self {
            original_ids: ids.clone(),
            active_ids: ids,
            current_index: clamped_idx,
            shuffle_enabled,
            repeat_mode,
            saved_position_ms: saved_position_ms.max(0),
            source_label: if source_label.is_empty() {
                "Pustaka Musik".to_string()
            } else {
                source_label
            },
        }
    }

    pub fn active_ids(&self) -> &[i64] {
        &self.active_ids
    }

    pub fn current_index(&self) -> i32 {
        self.current_index
    }

    pub fn current_track_id(&self) -> Option<i64> {
        if self.current_index < 0 {
            return None;
        }
        self.active_ids.get(self.current_index as usize).copied()
    }

    pub fn shuffle_enabled(&self) -> bool {
        self.shuffle_enabled
    }

    pub fn repeat_mode(&self) -> RepeatMode {
        self.repeat_mode
    }

    pub fn saved_position_ms(&self) -> i64 {
        self.saved_position_ms
    }

    pub fn source_label(&self) -> &str {
        &self.source_label
    }

    pub fn set_saved_position_ms(&mut self, position_ms: i64) {
        self.saved_position_ms = position_ms.max(0);
    }

    /// Replaces the entire queue and starts playback at `start_index`.
    /// When shuffle is already active, keeps the chosen track at index 0 and shuffles the rest.
    pub fn set_queue(&mut self, track_ids: Vec<i64>, start_index: usize, source_label: String) {
        self.original_ids = track_ids.clone();
        self.source_label = if source_label.trim().is_empty() {
            "Pustaka Musik".to_string()
        } else {
            source_label
        };
        self.saved_position_ms = 0;

        if track_ids.is_empty() {
            self.active_ids.clear();
            self.current_index = -1;
            return;
        }

        let safe_start = start_index.min(track_ids.len() - 1);
        if self.shuffle_enabled {
            let chosen = track_ids[safe_start];
            let mut rest: Vec<i64> = track_ids
                .into_iter()
                .enumerate()
                .filter_map(|(i, id)| if i == safe_start { None } else { Some(id) })
                .collect();
            rest.shuffle(&mut thread_rng());
            let mut shuffled = Vec::with_capacity(rest.len() + 1);
            shuffled.push(chosen);
            shuffled.extend(rest);
            self.active_ids = shuffled;
            self.current_index = 0;
        } else {
            self.active_ids = track_ids;
            self.current_index = safe_start as i32;
        }
    }

    /// Inserts a track directly after the currently playing item (or starts the queue if empty).
    pub fn play_next(&mut self, track_id: i64) {
        if self.active_ids.is_empty() {
            self.active_ids.push(track_id);
            self.original_ids.push(track_id);
            self.current_index = 0;
            self.saved_position_ms = 0;
            return;
        }
        let insert_pos = ((self.current_index.max(0) as usize) + 1).min(self.active_ids.len());
        self.active_ids.insert(insert_pos, track_id);
        self.original_ids.push(track_id);
    }

    /// Appends a track to the end of the active queue.
    pub fn add_to_queue(&mut self, track_id: i64) {
        let was_empty = self.active_ids.is_empty();
        self.active_ids.push(track_id);
        self.original_ids.push(track_id);
        if was_empty {
            self.current_index = 0;
            self.saved_position_ms = 0;
        }
    }

    /// Moves a queue item from `from_index` to `to_index`, keeping `current_index` locked
    /// onto the currently playing track seamlessly.
    pub fn move_item(&mut self, from_index: usize, to_index: usize) -> bool {
        let len = self.active_ids.len();
        if from_index >= len || to_index >= len || from_index == to_index {
            return false;
        }
        let moved = self.active_ids.remove(from_index);
        self.active_ids.insert(to_index, moved);

        let cur = self.current_index as usize;
        if cur == from_index {
            self.current_index = to_index as i32;
        } else if from_index < cur && to_index >= cur {
            self.current_index -= 1;
        } else if from_index > cur && to_index <= cur {
            self.current_index += 1;
        }

        if !self.shuffle_enabled {
            self.original_ids = self.active_ids.clone();
        }
        true
    }

    /// Removes a track at `index` from the queue and adjusts `current_index`.
    pub fn remove_at(&mut self, index: usize) -> bool {
        if index >= self.active_ids.len() {
            return false;
        }
        let removed_id = self.active_ids.remove(index);
        if let Some(orig_pos) = self.original_ids.iter().position(|&id| id == removed_id) {
            self.original_ids.remove(orig_pos);
        }

        if self.active_ids.is_empty() {
            self.current_index = -1;
            self.saved_position_ms = 0;
            return true;
        }

        let cur = self.current_index as usize;
        if index < cur {
            self.current_index -= 1;
        } else if index == cur && cur >= self.active_ids.len() {
            self.current_index = (self.active_ids.len() as i32) - 1;
            self.saved_position_ms = 0;
        }
        true
    }

    pub fn clear(&mut self) {
        self.active_ids.clear();
        self.original_ids.clear();
        self.current_index = -1;
        self.saved_position_ms = 0;
    }

    pub fn jump_to(&mut self, index: usize) -> Option<i64> {
        if index >= self.active_ids.len() {
            return None;
        }
        self.current_index = index as i32;
        self.saved_position_ms = 0;
        Some(self.active_ids[index])
    }

    /// Advances to the next track honoring `RepeatMode`.
    /// `manual_skip`: when true, Repeat One still advances to next track like real music players.
    pub fn next_track(&mut self, manual_skip: bool) -> Option<i64> {
        if self.active_ids.is_empty() {
            return None;
        }
        if !manual_skip && self.repeat_mode == RepeatMode::One {
            self.saved_position_ms = 0;
            return self.current_track_id();
        }
        let next = self.current_index + 1;
        if (next as usize) < self.active_ids.len() {
            self.current_index = next;
            self.saved_position_ms = 0;
            self.current_track_id()
        } else if self.repeat_mode == RepeatMode::All || (manual_skip && self.repeat_mode == RepeatMode::One) {
            self.current_index = 0;
            self.saved_position_ms = 0;
            self.current_track_id()
        } else {
            None
        }
    }

    /// Moves to the previous track honoring `RepeatMode::All` wrap-around.
    pub fn prev_track(&mut self) -> Option<i64> {
        if self.active_ids.is_empty() {
            return None;
        }
        if self.current_index > 0 {
            self.current_index -= 1;
            self.saved_position_ms = 0;
            self.current_track_id()
        } else if self.repeat_mode == RepeatMode::All {
            self.current_index = (self.active_ids.len() as i32) - 1;
            self.saved_position_ms = 0;
            self.current_track_id()
        } else {
            self.saved_position_ms = 0;
            self.current_track_id()
        }
    }

    /// Toggles shuffle while keeping the currently playing track uninterrupted.
    pub fn toggle_shuffle(&mut self) -> bool {
        self.shuffle_enabled = !self.shuffle_enabled;
        let current_id = self.current_track_id();

        if self.active_ids.len() <= 1 {
            return self.shuffle_enabled;
        }

        if self.shuffle_enabled {
            let mut rest: Vec<i64> = self
                .original_ids
                .iter()
                .copied()
                .filter(|id| Some(*id) != current_id)
                .collect();
            rest.shuffle(&mut thread_rng());
            let mut next_order = Vec::with_capacity(self.original_ids.len());
            if let Some(cid) = current_id {
                next_order.push(cid);
                self.current_index = 0;
            }
            next_order.extend(rest);
            self.active_ids = next_order;
        } else {
            self.active_ids = self.original_ids.clone();
            if let Some(cid) = current_id {
                self.current_index = self
                    .active_ids
                    .iter()
                    .position(|&id| id == cid)
                    .map(|p| p as i32)
                    .unwrap_or(0);
            }
        }
        self.shuffle_enabled
    }

    pub fn cycle_repeat_mode(&mut self) -> RepeatMode {
        self.repeat_mode = self.repeat_mode.next();
        self.repeat_mode
    }

    pub fn set_repeat_mode(&mut self, mode: RepeatMode) {
        self.repeat_mode = mode;
    }

    /// Prunes track IDs that were deleted during a local storage re-scan.
    pub fn prune_missing<F>(&mut self, exists: F)
    where
        F: Fn(i64) -> bool,
    {
        let current_id = self.current_track_id();
        self.active_ids.retain(|&id| exists(id));
        self.original_ids.retain(|&id| exists(id));
        if self.active_ids.is_empty() {
            self.current_index = -1;
            self.saved_position_ms = 0;
        } else if let Some(cid) = current_id {
            self.current_index = self
                .active_ids
                .iter()
                .position(|&id| id == cid)
                .map(|p| p as i32)
                .unwrap_or(0);
        } else {
            self.current_index = 0;
        }
    }
}
