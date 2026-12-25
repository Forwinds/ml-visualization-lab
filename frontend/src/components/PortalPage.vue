<script setup lang="ts">
import { username, loginDialog } from '../api/session'
import MyExperiments from './MyExperiments.vue'
defineProps<{ section: string; lastLab: string }>()
</script>

<template>
  <div class="portal" :class="{ welcome: section === 'home' }">
    <main v-if="section === 'home'" class="hero">
      <h1>机器学习实验台</h1>
      <p>亲手放置样本，一步步看懂 9 种机器学习算法。</p>
      <a class="pill" :href="'#' + lastLab">Let’s start <span aria-hidden="true">→</span></a>
    </main>
    <main v-else class="profile">
      <a :href="'#' + lastLab">← 返回实验台</a>
      <h1>个人中心</h1>
      <nav aria-label="个人中心">
        <a href="#profile" :aria-current="section === 'profile' ? 'page' : undefined">我的实验</a>
        <a href="#account" :aria-current="section === 'account' ? 'page' : undefined">账号管理</a>
      </nav>
      <section v-if="!username" class="panel">
        <p>登录后可以查看个人实验和账号信息。</p>
        <button type="button" @click="loginDialog = 'login'">登录</button>
      </section>
      <MyExperiments v-else-if="section === 'profile'" :key="username" :user="username" />
      <section v-else class="panel">
        <h2>账号信息</h2>
        <p>用户名　<strong>{{ username }}</strong></p>
        <p>退出登录前，请先保存实验进度。</p>
      </section>
    </main>
  </div>
</template>

<style scoped>
.portal { min-height: calc(100svh - var(--bar)); position: relative; color: white; }
.welcome { display: grid; }
.pill, nav { display: flex; align-items: center; }
a { color: inherit; text-decoration: none; }
.hero { position: relative; text-align: center; align-self: center; padding: 40px 16px 19svh; }
h1 { margin: 0; }
.hero h1 { font-size: clamp(38px, 6.6vw, 96px); letter-spacing: .035em; line-height: 1.2; }
.hero p { margin: 24px auto 40px; font-size: clamp(15px, 1.6vw, 23px); line-height: 1.7; }
.pill { width: fit-content; gap: 22px; padding: 12px 22px; background: white; color: #102e42; border-radius: 50px; font-weight: 650; }
.hero .pill { margin: auto; padding: 15px 30px; font-size: 20px; box-shadow: 0 9px 32px #07163138; transition: transform .2s; }
.pill:hover { transform: translateY(-3px); background: #d8fff2; }
.pill span { font-size: 26px; line-height: 1; }
.profile { max-width: 1160px; padding: 40px 5vw; margin: auto; overflow-wrap: anywhere; }
.profile h1 { margin: 22px 0; font-size: 40px; }
nav { gap: 27px; margin-bottom: 20px; }
nav a { padding: 10px 0; border-bottom: 3px solid transparent; }
nav a[aria-current] { color: #92ffe0; border-color: currentColor; font-weight: 700; }
.profile .panel { color: var(--ink); }
.profile p { color: var(--muted); }
@media (max-width: 560px) {

  .hero p { max-width: 19em; }
}
</style>
