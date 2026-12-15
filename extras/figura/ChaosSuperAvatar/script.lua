--[[ ChaosSuper base avatar for Figura
  ChaosSuper puts status effects on you that this script reads:
    chaossuper:super_form    while transformed; amplifier = form   (0 super, 1 hyper, 2 master, 3 burning, 4 omega, 5 dark, 6 neo, 7 true)
    chaossuper:transforming  during the transformation animation   (same amplifiers)
    chaossuper:merged_form   hidden, when two forms are merged; amplifier = the second form (same numbers)
    chaossuper:personality   always, hidden; amplifier = personality (see PERSONALITIES; a Copycat shows its copy)
  Effects are only visible to you, so the host reads them and pings the result to everyone.

  Out of the box this works with NO model: a coloured nameplate, form particles and a glow.
  To go further, add a model.bbmodel to this folder and give it any of these (all optional):
    bones:      SuperQuills, HyperQuills, DarkQuills, NeoVisor, MasterAura, BurningFlames, OmegaWings, PersonalityBadge
    animations: transform, super_idle, revert
  and edit the ON_* functions at the bottom. ]]

local FORMS = {[0] = "super", "hyper", "master", "burning", "omega", "dark", "neo", "true"}
local PERSONALITIES = {[0] = "speedy", "clever", "tough", "edgy", "kind", "fiery", "psychic", "sly", "easygoing", "mechanical", "copycat"}
local FORM_COLOR = {none = "white", super = "gold", hyper = "light_purple", master = "green", burning = "red", omega = "dark_purple",
                    dark = "dark_purple", neo = "aqua", ["true"] = "white"}
local FORM_PARTICLE = {super = "minecraft:end_rod", hyper = "minecraft:glow", master = "minecraft:happy_villager",
                       burning = "minecraft:flame", omega = "minecraft:reverse_portal", dark = "minecraft:smoke", neo = "minecraft:glow", ["true"] = "minecraft:totem_of_undying"}

-- state everyone knows (set by pings)
local state = {form = "none", form2 = "none", transforming = false, personality = "none"}

-- ---------------------------------------------------------------- helpers
local function bone(name)
  local ok, b = pcall(function() return models.model[name] end)
  if ok then return b end
end
local function show(name, on) local b = bone(name); if b then b:setVisible(on) end end
local function anim(name, play)
  local ok, a = pcall(function() return animations.model[name] end)
  if ok and a then if play then a:play() else a:stop() end end
end
local function particle(id, pos, vel)
  -- newer Figura: particles[id]:pos(..):spawn(); older: particles:newParticle(id, pos, vel)
  if not pcall(function() particles[id]:pos(pos):velocity(vel or vec(0, 0, 0)):spawn() end) then
    pcall(function() particles:newParticle(id, pos, vel or vec(0, 0, 0)) end)
  end
end

-- ---------------------------------------------------------------- what to do (edit these!)
local function ON_FORM(form, transforming, form2)
  local function is(f) return form == f or form2 == f end
  show("SuperQuills", is("super") or is("master"))
  show("HyperQuills", is("hyper"))
  show("MasterAura", is("master"))
  show("BurningFlames", is("burning"))
  show("OmegaWings", is("omega"))
  show("DarkQuills", is("dark"))
  show("NeoVisor", is("neo"))
  if transforming then anim("transform", true) end
  if form ~= "none" and not transforming then anim("super_idle", true) else anim("super_idle", false) end
end

local function ON_REVERT()
  anim("revert", true)
end

local function ON_PERSONALITY(p)
  show("PersonalityBadge", p ~= "none")
end

local function nameplateText()
  local name = player:getName()
  local parts = {{text = name}}
  if state.form ~= "none" then
    local label = state.form:upper() .. (state.form2 ~= "none" and (" + " .. state.form2:upper()) or "")
    table.insert(parts, {text = " \u{2726} " .. (state.transforming and "..." or label), color = FORM_COLOR[state.form], bold = true})
  end
  if state.personality ~= "none" then
    table.insert(parts, {text = " [" .. state.personality .. "]", color = "gray"})
  end
  return toJson(parts)
end

-- ---------------------------------------------------------------- syncing (host reads effects, pings everyone)
function pings.chaos(form, transforming, personality, form2)
  local was = state.form
  state.form, state.transforming, state.personality, state.form2 = form, transforming, personality, form2 or "none"
  if was ~= "none" and form == "none" then ON_REVERT() end
  ON_FORM(form, transforming, state.form2)
  ON_PERSONALITY(personality)
  nameplate.ENTITY:setText(nameplateText())
end

local last = ""
local resync = 0
function events.tick()
  if not player:isLoaded() then return end
  if host:isHost() then
    local form, transforming, personality, form2 = "none", false, "none", "none"
    for _, e in ipairs(player:getStatusEffects()) do
      local n = tostring(e.name)
      if n:find("super_form") then form = FORMS[e.amplifier] or "super" end
      if n:find("chaossuper.transforming") or n:find("chaossuper:transforming") then transforming = true; form = FORMS[e.amplifier] or form end
      if n:find("chaossuper.personality") or n:find("chaossuper:personality") then personality = PERSONALITIES[e.amplifier] or "none" end
      if n:find("merged_form") then form2 = FORMS[e.amplifier] or "none" end
    end
    local key = form .. form2 .. tostring(transforming) .. personality
    resync = resync + 1
    -- ping on change, and re-send every 10 s so people who join later see you right
    if key ~= last or resync >= 200 then
      last, resync = key, 0
      pings.chaos(form, transforming, personality, form2)
    end
  end

  -- effects everyone sees
  if state.form ~= "none" then
    local pos = player:getPos() + vec(0, 1, 0)
    local f = (state.form2 ~= "none" and world.getTime() % 20 >= 10) and state.form2 or state.form
    local id = FORM_PARTICLE[f] or "minecraft:end_rod"
    if world.getTime() % 3 == 0 then
      particle(id, pos + vec(math.random() - 0.5, math.random() * 1.2 - 0.5, math.random() - 0.5))
    end
  end
end

function events.render(delta, context)
  -- a soft glow while transformed (needs a model; the vanilla skin can't glow)
  local glowing = state.form ~= "none"
  pcall(function() models.model:setPrimaryRenderType(glowing and "EMISSIVE_SOLID" or nil) end)
end
