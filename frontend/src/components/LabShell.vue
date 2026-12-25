<script setup lang="ts">
import { groups, labAnchor } from '../algorithms'

defineProps<{ section: string; historyLink: string }>()
</script>

<template>
  <div class="lab-shell">
    <aside class="lab-sidebar">
      <nav class="lab-nav" aria-label="实验台导航">
        <div v-for="group in groups" :key="group.title" class="nav-group">
          <span class="nav-label">{{ group.title }}</span>
          <a v-for="item in group.items" :key="item.id" :href="'#' + labAnchor(item.id)"
             :aria-current="section === labAnchor(item.id) ? 'location' : undefined">
            <span class="nav-icon" :class="'nav-icon-' + item.icon" aria-hidden="true"><i v-if="item.icon === 'tree'"></i></span>
            {{ item.title }}
          </a>
        </div>
        <a :href="historyLink" :aria-current="'#' + section === historyLink ? 'location' : undefined">
          <span class="nav-icon nav-icon-history" aria-hidden="true"></span>
          实验历史
        </a>
      </nav>
    </aside>
    <slot />
  </div>
</template>
