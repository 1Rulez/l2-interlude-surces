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
   private static final int[] AUGMENT_SINGLE_NUKE_IDS = {3165, 3167, 3168, 3170}; // Item Skill: Prominence / Hydro Blast / Hurricane / Solar Flare
   private static final int AUGMENT_SINGLE_NUKE_LEVEL = 10; // power 110, range 900, reuse 6s

   public CardinalAI(FakePlayer character) {
      super(character);
      grantAugmentedSingleNukes(character);
   }

   private static void grantAugmentedSingleNukes(FakePlayer player) {
      if (player == null) {
         return;
      }
      for (int skillId : AUGMENT_SINGLE_NUKE_IDS) {
         if (player.getSkill(skillId) == null) {
            final L2Skill skill = SkillTable.getInstance().getInfo(skillId, AUGMENT_SINGLE_NUKE_LEVEL);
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
      for (int i = 0; i < AUGMENT_SINGLE_NUKE_IDS.length; i++) {
         spells.add(new OffensiveSpell(AUGMENT_SINGLE_NUKE_IDS[i], i + 1));
      }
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
      _selfSupportSpells.add(new SupportSpell(1401, SpellUsageCondition.LESSHPPERCENT, 70, 1)); // Major Heal (self)
      return _selfSupportSpells;
   }
}
