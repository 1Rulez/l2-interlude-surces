package phantom.ai.classes;

import java.util.ArrayList;
import java.util.List;
import com.l2jmega.gameserver.data.SkillTable;
import com.l2jmega.gameserver.model.L2Skill;
import com.l2jmega.gameserver.model.ShotType;
import com.l2jmega.gameserver.model.actor.Creature;
import phantom.FakePlayer;
import phantom.FakePlayerConfig;
import phantom.ai.AdvancedCombatAI;
import phantom.ai.addon.IHealer;
import phantom.helpers.FakeHelpers;
import phantom.model.HealingSpell;
import phantom.model.OffensiveSpell;
import phantom.model.SpellUsageCondition;
import phantom.model.SupportSpell;

public class CardinalAI extends AdvancedCombatAI implements IHealer {
   private static final int AUGMENT_PROMINENCE_SINGLE = 3165;
   private static final int AUGMENT_PROMINENCE_AREA = 3173;
   private static final int AUGMENT_PROMINENCE_AURA = 3180;
   private static final int AUGMENT_PROMINENCE_LEVEL = 10;

   public CardinalAI(FakePlayer character) {
      super(character);
      grantAugmentedProminenceSkills(character);
   }

   private static void grantAugmentedProminenceSkills(FakePlayer player) {
      if (player == null) {
         return;
      }
      for (int skillId : new int[] {AUGMENT_PROMINENCE_SINGLE, AUGMENT_PROMINENCE_AREA, AUGMENT_PROMINENCE_AURA}) {
         if (player.getSkill(skillId) == null) {
            final L2Skill skill = SkillTable.getInstance().getInfo(skillId, AUGMENT_PROMINENCE_LEVEL);
            if (skill != null) {
               player.addSkill(skill, false);
            }
         }
      }
   }

   @Override
   public void thinkAndAct() {
      super.thinkAndAct();
      if (this._fakePlayer.isInOlympiadMode() || this.isActiveSiegeParticipant()) {
         return;
      }
      this.setBusyThinking(true);
      this.scheduleDespawnOnce(FakePlayerConfig.DESPAWN_PVP_RANDOM_TIME_1 * 60 * 1000, FakePlayerConfig.DESPAWN_PVP_RANDOM_TIME_2 * 60 * 1000);
      this.handleShots();
      this.selfSupportBuffs();
      this.tryTargetingLowestHpTargetInRadius(this._fakePlayer, FakePlayer.class, FakeHelpers.getTestTargetRange());

      if (shouldHealCurrentTarget()) {
         this.tryHealingTarget(this._fakePlayer);
      } else {
         this.tryTargetRandomCreatureByTypeInRadius(FakeHelpers.getTestTargetClass(), FakeHelpers.getTestTargetRange());
         this.tryAttackingUsingMageOffensiveSkill();
      }
      this.setBusyThinking(false);
   }

   private boolean shouldHealCurrentTarget() {
      if (!(this._fakePlayer.getTarget() instanceof Creature)) {
         return false;
      }
      final Creature target = (Creature) this._fakePlayer.getTarget();
      if (target.isDead()) {
         return false;
      }
      final double hpPercent = 100.0 * target.getCurrentHp() / Math.max(1, target.getMaxHp());
      return hpPercent <= 70;
   }

   @Override
   protected ShotType getShotType() {
      return ShotType.BLESSED_SPIRITSHOT;
   }

   @Override
   protected List<OffensiveSpell> getOffensiveSpells() {
      List<OffensiveSpell> spells = new ArrayList<>();
      spells.add(new OffensiveSpell(AUGMENT_PROMINENCE_SINGLE, 1)); // Item Skill: Prominence (single target)
      spells.add(new OffensiveSpell(AUGMENT_PROMINENCE_AREA, 2)); // Item Skill: Prominence (area)
      spells.add(new OffensiveSpell(AUGMENT_PROMINENCE_AURA, 3)); // Item Skill: Prominence (aura)
      spells.add(new OffensiveSpell(1399, 4)); // Mana Storm
      spells.add(new OffensiveSpell(1398, 5)); // Mana Burn
      spells.add(new OffensiveSpell(1394, 6)); // Trance
      return spells;
   }

   @Override
   protected List<HealingSpell> getHealingSpells() {
      List<HealingSpell> _healingSpells = new ArrayList<>();
      _healingSpells.add(new HealingSpell(1401, L2Skill.SkillTargetType.TARGET_ONE, 70, 1));        // Major Heal
      _healingSpells.add(new HealingSpell(1402, L2Skill.SkillTargetType.TARGET_PARTY, 50, 2));      // Major Group Heal
      _healingSpells.add(new HealingSpell(1335, L2Skill.SkillTargetType.TARGET_PARTY, 40, 3));      // Balance Life
      return _healingSpells;
   }

   @Override
   protected List<SupportSpell> getSelfSupportSpells() {
      List<SupportSpell> _selfSupportSpells = new ArrayList<>();
      _selfSupportSpells.add(new SupportSpell(2037, SpellUsageCondition.LESSHPPERCENT, 85, 1)); // Greater Healing Potion
      _selfSupportSpells.add(new SupportSpell(2166, SpellUsageCondition.MISSINGCP, 500, 1)); // CP Gauge Potion
      _selfSupportSpells.add(new SupportSpell(2005, SpellUsageCondition.MISSINGMP, 2000, 1)); // Nectar
      _selfSupportSpells.add(new SupportSpell(1409, SpellUsageCondition.NONE, 0, 2));  // Cleanse
      return _selfSupportSpells;
   }
}
