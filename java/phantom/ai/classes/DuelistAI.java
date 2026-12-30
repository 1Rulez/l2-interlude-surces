package phantom.ai.classes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import com.l2jmega.gameserver.model.ShotType;
import phantom.FakePlayer;
import phantom.FakePlayerConfig;
import phantom.ai.AdvancedCombatAI;
import phantom.ai.addon.IConsumableSpender;
import phantom.helpers.FakeHelpers;
import phantom.model.HealingSpell;
import phantom.model.OffensiveSpell;
import phantom.model.SpellUsageCondition;
import phantom.model.SupportSpell;

public class DuelistAI extends AdvancedCombatAI implements IConsumableSpender {
   public DuelistAI(FakePlayer character) {
      super(character);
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
      this.tryTargetRandomCreatureByTypeInRadius(FakeHelpers.getTestTargetClass(), FakeHelpers.getTestTargetRange());
      this.tryAttackingUsingFighterOffensiveSkill();
      this.setBusyThinking(false);
   }

   @Override
   protected ShotType getShotType() {
      return ShotType.SOULSHOT;
   }

   @Override
   protected double changeOfUsingSkill() {
      return 0.5;
   }

   @Override
   protected List<OffensiveSpell> getOffensiveSpells() {
      List<OffensiveSpell> _offensiveSpells = new ArrayList<>();
      _offensiveSpells.add(new OffensiveSpell(345, 2)); // Sonic Rage
      _offensiveSpells.add(new OffensiveSpell(261, 1)); // Triple Sonic Slash
      _offensiveSpells.add(new OffensiveSpell(5, 3)); // Double Sonic Slash
      _offensiveSpells.add(new OffensiveSpell(6, 4)); // Sonic Blaster
      _offensiveSpells.add(new OffensiveSpell(1, 5)); // Triple Slash
      return _offensiveSpells;
   }

   @Override
   protected List<SupportSpell> getSelfSupportSpells() {
      List<SupportSpell> _selfSupportSpells = new ArrayList<>();
      _selfSupportSpells.add(new SupportSpell(78, 1)); // War Cry
      _selfSupportSpells.add(new SupportSpell(297, 2)); // Duelist Spirit
      _selfSupportSpells.add(new SupportSpell(442, SpellUsageCondition.LESSHPPERCENT, 30, 3)); // Sonic Barrier
      _selfSupportSpells.add(new SupportSpell(121, SpellUsageCondition.LESSHPPERCENT, 25, 1)); // Battle Roar
      _selfSupportSpells.add(new SupportSpell(2037, SpellUsageCondition.LESSHPPERCENT, 85, 1)); // Greater Healing Potion
      _selfSupportSpells.add(new SupportSpell(440, SpellUsageCondition.MISSINGCP, 1000, 3)); // Braveheart
      _selfSupportSpells.add(new SupportSpell(2166, SpellUsageCondition.MISSINGCP, 500, 1)); // CP Gauge Potion
      _selfSupportSpells.add(new SupportSpell(2005, SpellUsageCondition.MISSINGMP, 2000, 1)); // Nectar
      return _selfSupportSpells;
   }

   @Override
   protected List<HealingSpell> getHealingSpells() {
      return Collections.emptyList();
   }
}
