/*
 * This program is free software: you can redistribute it and/or modify it under
 * the terms of the GNU General Public License as published by the Free Software
 * Foundation, either version 3 of the License, or (at your option) any later
 * version.
 * 
 * This program is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS
 * FOR A PARTICULAR PURPOSE. See the GNU General Public License for more
 * details.
 * 
 * You should have received a copy of the GNU General Public License along with
 * this program. If not, see <http://www.gnu.org/licenses/>.
 */
package com.l2jmega.gameserver.instancemanager;



import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.LineNumberReader;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.l2jmega.commons.concurrent.ThreadPool;

import com.l2jmega.Config;
import com.l2jmega.L2DatabaseFactory;
import com.l2jmega.gameserver.NewZoneVote;
import com.l2jmega.gameserver.data.MapRegionTable;
import com.l2jmega.gameserver.model.Announcement;
import com.l2jmega.gameserver.model.World;
import com.l2jmega.gameserver.model.actor.instance.Player;
import com.l2jmega.gameserver.model.base.ClassId;
import com.l2jmega.gameserver.model.location.Location;
import com.l2jmega.gameserver.model.zone.L2ZoneType;
import com.l2jmega.gameserver.model.zone.ZoneId;
import com.l2jmega.gameserver.model.zone.type.L2CustomZone;
import com.l2jmega.gameserver.model.zone.type.L2PvPZone;
import com.l2jmega.gameserver.model.zone.type.L2TownZone;

import com.l2jmega.gameserver.network.serverpackets.CreatureSay;
import com.l2jmega.gameserver.network.serverpackets.PlaySound;
import com.l2jmega.gameserver.network.serverpackets.TutorialCloseHtml;
import com.l2jmega.gameserver.taskmanager.PvpFlagTaskManager;
import com.l2jmega.util.CloseUtil;
import com.l2jmega.util.Rnd;

import phantom.FakePlayer;
import phantom.FakePlayerConfig;
import phantom.FakePlayerManager;

/**
 * @author Computador
 */
public class VoteZone
{
	protected static final Logger _log = Logger.getLogger(VoteZone.class.getName());
	
	public static boolean startzone_1 = false;
	public static boolean startzone_2 = false;
	public static boolean startzone_3 = false;
	public static boolean startzone_4 = false;
	public static boolean startzone_5 = false;
	public static boolean startzone_6 = false;
	public static boolean startzone_7 = false;
	public static boolean startzone_8 = false;
	
	public static boolean empate = false;
	
	public static boolean zone_1 = false;
	public static int _zone_1_locsCount = 0;
	public static ArrayList<Location> _zone_1_Loc = new ArrayList<>();
	
	public static boolean zone_2 = false;
	public static int _zone_2_locsCount = 0;
	public static ArrayList<Location> _zone_2_Loc = new ArrayList<>();
	
	public static boolean zone_3 = false;
	public static int _zone_3_locsCount = 0;
	public static ArrayList<Location> _zone_3_Loc = new ArrayList<>();
	
	public static boolean zone_4 = false;
	public static int _zone_4_locsCount = 0;
	public static ArrayList<Location> _zone_4_Loc = new ArrayList<>();
	
	public static boolean zone_5 = false;
	public static int _zone_5_locsCount = 0;
	public static ArrayList<Location> _zone_5_Loc = new ArrayList<>();
	
	public static boolean zone_6 = false;
	public static int _zone_6_locsCount = 0;
	public static ArrayList<Location> _zone_6_Loc = new ArrayList<>();
	
	public static boolean zone_7 = false;
	public static int _zone_7_locsCount = 0;
	public static ArrayList<Location> _zone_7_Loc = new ArrayList<>();
	
	public static boolean zone_8 = false;
	public static int _zone_8_locsCount = 0;
	public static ArrayList<Location> _zone_8_Loc = new ArrayList<>();
	
	public static boolean selected_zone_1 = false;	  
	public static boolean selected_zone_2 = false;	  
	public static boolean selected_zone_3 = false;	  
	public static boolean selected_zone_4 = false;
	public static boolean selected_zone_5 = false;	  
	public static boolean selected_zone_6 = false;	  
	public static boolean selected_zone_7 = false;	
	
	private static final int GIRAN_TOWN_ID = 9;
	private static final int GIRAN_EVICT_SPREAD = 650;
	private static final int GIRAN_FALLBACK_X = 82698;
	private static final int GIRAN_FALLBACK_Y = 148638;
	private static final int GIRAN_FALLBACK_Z = -3473;
	private static final long FAKE_CAP_SWEEP_INITIAL_DELAY_MS = 3000L;
	private static final long FAKE_CAP_SWEEP_INTERVAL_MS = 2000L;
	
	private static volatile int _cachedShapeZoneId = -1;
	private static volatile int _cachedShapeSignature = 0;
	private static volatile List<L2ZoneType> _cachedShapeZones = Collections.emptyList();
	
	private static VoteZone _instance;
	
	public static VoteZone getInstance()
	{
		if (_instance == null)
		{
			_instance = new VoteZone();
		}
		return _instance;
	}
	
	public VoteZone()
	{
		_log.info("PvpZone: Loading zones...");
		getInitRandomZone();
		LocsZone1();
		LocsZone2();
		LocsZone3();
		LocsZone4();
		LocsZone5();
		LocsZone6();
		LocsZone7();
		ThreadPool.scheduleAtFixedRate(VoteZone::enforceActiveVoteZoneFakeCap, FAKE_CAP_SWEEP_INITIAL_DELAY_MS, FAKE_CAP_SWEEP_INTERVAL_MS);
	}

	private static int getZoneReloadSignature()
	{
		int signature = 1;
		for (L2PvPZone zone : ZoneManager.getInstance().getAllZones(L2PvPZone.class))
			signature = 31 * signature + System.identityHashCode(zone);
		for (L2CustomZone zone : ZoneManager.getInstance().getAllZones(L2CustomZone.class))
			signature = 31 * signature + System.identityHashCode(zone);
		return signature;
	}
	
	private static int countLocationsInsideZone(List<Location> locs, L2ZoneType zone)
	{
		int count = 0;
		for (Location loc : locs)
		{
			if (loc != null && zone.isInsideZone(loc.getX(), loc.getY(), loc.getZ()))
				count++;
		}
		return count;
	}
	
	private static List<L2ZoneType> getActiveZoneShapes(int zoneId)
	{
		if (zoneId < 1)
			return Collections.emptyList();
		
		final ArrayList<Location> locs = getVoteZoneLocations(zoneId);
		if (locs == null || locs.isEmpty())
			return Collections.emptyList();
		
		final int signature = getZoneReloadSignature();
		if (_cachedShapeZoneId == zoneId && _cachedShapeSignature == signature)
			return _cachedShapeZones;
		
		final int requiredMatches = Math.max(1, (locs.size() + 1) / 2);
		final List<L2ZoneType> matched = new ArrayList<>();
		for (L2PvPZone zone : ZoneManager.getInstance().getAllZones(L2PvPZone.class))
		{
			if (countLocationsInsideZone(locs, zone) >= requiredMatches)
				matched.add(zone);
		}
		if (matched.isEmpty())
		{
			for (L2CustomZone zone : ZoneManager.getInstance().getAllZones(L2CustomZone.class))
			{
				if (countLocationsInsideZone(locs, zone) >= requiredMatches)
					matched.add(zone);
			}
		}
		
		if (!matched.isEmpty())
		{
			_cachedShapeZoneId = zoneId;
			_cachedShapeSignature = signature;
			_cachedShapeZones = Collections.unmodifiableList(matched);
			return _cachedShapeZones;
		}
		return Collections.emptyList();
	}
	
	private static boolean isInsideActiveVoteZone(int zoneId, int x, int y, int z)
	{
		if (zoneId < 1)
			return false;
		
		for (L2ZoneType shape : getActiveZoneShapes(zoneId))
		{
			if (shape.isInsideZone(x, y, z))
				return true;
		}
		
		final ArrayList<Location> locs = getVoteZoneLocations(zoneId);
		if (locs != null && !locs.isEmpty())
		{
			final int radius = Math.max(1500, Config.VOTEZONE_RANDOM_RANGE + 1200);
			final long radiusSq = (long) radius * radius;
			for (Location loc : locs)
			{
				if (loc == null)
					continue;
				final long dx = x - loc.getX();
				final long dy = y - loc.getY();
				if ((dx * dx) + (dy * dy) <= radiusSq)
					return true;
			}
		}
		return false;
	}
	
	private static boolean isInsideActiveVoteZone(FakePlayer fake)
	{
		final int zoneId = getCurrentZoneId();
		if (zoneId < 1 || fake == null)
			return false;
		if (isInsideActiveVoteZone(zoneId, fake.getX(), fake.getY(), fake.getZ()))
			return true;
		
		final ArrayList<Location> locs = getVoteZoneLocations(zoneId);
		if (locs == null || locs.isEmpty())
		{
			final List<L2ZoneType> shapes = getActiveZoneShapes(zoneId);
			if (shapes.isEmpty())
				return fake.isInsideZone(ZoneId.PVP_CUSTOM) || fake.isInsideZone(ZoneId.CUSTOM);
		}
		return false;
	}
	
	public static boolean isInsideActiveVoteZone(int x, int y, int z)
	{
		final int zoneId = getCurrentZoneId();
		return zoneId > 0 && isInsideActiveVoteZone(zoneId, x, y, z);
	}
	
	private static boolean isProtectedFromVoteZoneCap(FakePlayer fake)
	{
		if (fake == null || !fake.isOnline())
			return true;
		if (fake.isInOlympiadMode() || fake.isOlympiadProtection() || fake.getOlympiadGameId() != -1)
			return true;
		if (fake.isInArenaEvent() || fake.isFakeEvent() || fake.isFakeKTBEvent() || fake.isTour())
			return true;
		if (fake.isInSiege() || fake.getSiegeState() > 0)
			return true;
		return false;
	}
	
	private static int getEvictionPriority(FakePlayer fake)
	{
		if (fake == null || fake.isDead())
			return 0;
		if (!fake.isFakePvp() && !fake.isFakeFarm())
			return 1;
		if (fake.isFakeFarm())
			return 2;
		return 3;
	}
	
	private static Location getVoteZoneEvictionLocation()
	{
		final L2TownZone giran = MapRegionTable.getTown(GIRAN_TOWN_ID);
		if (giran != null)
		{
			final List<Location> spawns = giran.getSpawns();
			if (spawns != null && !spawns.isEmpty())
			{
				final Location base = spawns.get(Rnd.get(0, spawns.size() - 1));
				if (base != null)
				{
					return new Location(
						base.getX() + Rnd.get(-GIRAN_EVICT_SPREAD, GIRAN_EVICT_SPREAD),
						base.getY() + Rnd.get(-GIRAN_EVICT_SPREAD, GIRAN_EVICT_SPREAD),
						base.getZ());
				}
			}
		}
		return new Location(
			GIRAN_FALLBACK_X + Rnd.get(-450, 450),
			GIRAN_FALLBACK_Y + Rnd.get(-450, 450),
			GIRAN_FALLBACK_Z);
	}
	
	private static boolean evictFakeFromActiveVoteZone(FakePlayer fake, int zoneId)
	{
		if (isProtectedFromVoteZoneCap(fake))
			return false;
		
		Location destination = getVoteZoneEvictionLocation();
		if (isInsideActiveVoteZone(zoneId, destination.getX(), destination.getY(), destination.getZ()))
			destination = new Location(GIRAN_FALLBACK_X, GIRAN_FALLBACK_Y, GIRAN_FALLBACK_Z);
		
		try
		{
			if (fake.isDead())
			{
				fake.doRevive();
				fake.heal();
			}
			fake.setTarget(null);
			fake.abortAttack();
			fake.abortCast();
			fake.stopMove(null);
			if (fake.getFakeAi() != null)
				fake.getFakeAi().setBusyThinking(false);
			fake.teleToLocation(destination.getX(), destination.getY(), destination.getZ(), 0);
			fake.setLastCords(destination.getX(), destination.getY(), destination.getZ());
			return true;
		}
		catch (Exception e)
		{
			_log.log(Level.WARNING, "[VoteZone] Failed to evict fake " + fake.getName() + " from active VoteZone.", e);
			return false;
		}
	}
	
	private static synchronized int countFakePlayersInActiveVoteZone()
	{
		final int zoneId = getCurrentZoneId();
		if (zoneId < 1)
			return 0;
		
		int count = 0;
		for (FakePlayer fake : FakePlayerManager.getFakePlayers())
		{
			if (fake == null || !fake.isOnline())
				continue;
			if (isInsideActiveVoteZone(fake))
				count++;
		}
		return count;
	}
	
	public static synchronized boolean isActiveVoteZoneFakeCapReached()
	{
		final int maxFakes = FakePlayerConfig.VOTE_ZONE_FAKE_PLAYER_COUNT_MAX;
		final int zoneId = getCurrentZoneId();
		if (maxFakes <= 0 || zoneId < 1)
			return false;
		return countFakePlayersInActiveVoteZone() >= maxFakes;
	}
	
	public static synchronized boolean isActiveVoteZoneFakeCapReachedAt(int x, int y, int z)
	{
		final int maxFakes = FakePlayerConfig.VOTE_ZONE_FAKE_PLAYER_COUNT_MAX;
		final int zoneId = getCurrentZoneId();
		if (maxFakes <= 0 || zoneId < 1)
			return false;
		if (!isInsideActiveVoteZone(zoneId, x, y, z))
			return false;
		return countFakePlayersInActiveVoteZone() >= maxFakes;
	}
	
	private static synchronized void enforceActiveVoteZoneFakeCap()
	{
		final int maxFakes = FakePlayerConfig.VOTE_ZONE_FAKE_PLAYER_COUNT_MAX;
		final int zoneId = getCurrentZoneId();
		if (maxFakes <= 0 || zoneId < 1)
			return;
		
		final List<FakePlayer> inside = new ArrayList<>();
		for (FakePlayer fake : FakePlayerManager.getFakePlayers())
		{
			if (fake == null || !fake.isOnline())
				continue;
			if (isInsideActiveVoteZone(fake))
				inside.add(fake);
		}
		if (inside.size() <= maxFakes)
			return;
		
		final int excess = inside.size() - maxFakes;
		final List<FakePlayer> candidates = new ArrayList<>();
		for (FakePlayer fake : inside)
		{
			if (!isProtectedFromVoteZoneCap(fake))
				candidates.add(fake);
		}
		if (candidates.isEmpty())
			return;
		
		Collections.shuffle(candidates);
		candidates.sort(Comparator.comparingInt(VoteZone::getEvictionPriority));
		int evicted = 0;
		for (int i = 0; i < candidates.size() && evicted < excess; i++)
		{
			if (evictFakeFromActiveVoteZone(candidates.get(i), zoneId))
				evicted++;
		}
		if (evicted > 0)
		{
			_log.info("[VoteZone] Fake cap enforced (" + maxFakes + "): moved " + evicted
				+ " fake(s) from active VoteZone to Giran, before=" + inside.size()
				+ ", after=" + (inside.size() - evicted) + ".");
		}
	}

	private static synchronized void relocateEligibleFakePlayersToActiveZone(int previousZoneId)
	{
		enforceActiveVoteZoneFakeCap();
		
		final int zoneId = getCurrentZoneId();
		if (zoneId < 1)
			return;
		
		final int maxFakes = FakePlayerConfig.VOTE_ZONE_FAKE_PLAYER_COUNT_MAX;
		final int currentInside = maxFakes > 0 ? countFakePlayersInActiveVoteZone() : 0;
		final int capacity = maxFakes > 0 ? Math.max(0, maxFakes - currentInside) : Integer.MAX_VALUE;
		if (capacity <= 0)
		{
			_log.info("[VoteZone] Relocated fake players: 0 (hard cap reached, inside=" + currentInside + ", limit=" + maxFakes + ")");
			return;
		}
		
		final List<FakePlayer> eligible = new ArrayList<>();
		for (FakePlayer fake : FakePlayerManager.getFakePlayers())
		{
			if (!shouldRelocateFakePlayer(fake, previousZoneId))
				continue;
			if (isInsideActiveVoteZone(zoneId, fake.getX(), fake.getY(), fake.getZ()))
				continue;
			eligible.add(fake);
		}
		
		Collections.shuffle(eligible);
		int relocated = 0;
		for (FakePlayer fake : eligible)
		{
			if (maxFakes > 0 && relocated >= capacity)
				break;
			if (isInsideActiveVoteZone(zoneId, fake.getX(), fake.getY(), fake.getZ()))
				continue;
			if (!teleportToZone(fake, zoneId))
				continue;
			
			fake.setTarget(null);
			fake.abortAttack();
			fake.abortCast();
			relocated++;
		}
		
		_log.info("[VoteZone] Relocated fake players: " + relocated + (maxFakes > 0 ? " (limit " + maxFakes + ", inside before=" + currentInside + ")" : " (no limit)"));
	}

	private static boolean wasInPreviousVoteZone(FakePlayer fake, int zoneId)
	{
		if (fake == null || zoneId < 1)
			return false;

		if (fake.isInsideZone(ZoneId.CUSTOM))
			return true;

		final ArrayList<Location> locs = getVoteZoneLocations(zoneId);
		if (locs == null || locs.isEmpty())
			return false;

		final int radius = Math.max(1500, Config.VOTEZONE_RANDOM_RANGE + 1200);
		final long radiusSq = (long) radius * radius;

		for (Location loc : locs)
		{
			if (loc == null)
				continue;

			final long dx = fake.getX() - loc.getX();
			final long dy = fake.getY() - loc.getY();
			if ((dx * dx) + (dy * dy) <= radiusSq)
				return true;

			final long lastDx = fake.getLastX() - loc.getX();
			final long lastDy = fake.getLastY() - loc.getY();
			if ((lastDx * lastDx) + (lastDy * lastDy) <= radiusSq)
				return true;
		}

		return false;
	}

	private static boolean wasInPreviousVoteZone(Player player, int zoneId)
	{
		if (player == null || zoneId < 1)
			return false;

		if (player.isInsideZone(ZoneId.CUSTOM) || player.isInsideZone(ZoneId.PVP_CUSTOM))
			return true;

		final ArrayList<Location> locs = getVoteZoneLocations(zoneId);
		if (locs == null || locs.isEmpty())
			return false;

		final int radius = Math.max(1500, Config.VOTEZONE_RANDOM_RANGE + 1200);
		final long radiusSq = (long) radius * radius;

		for (Location loc : locs)
		{
			if (loc == null)
				continue;

			final long dx = player.getX() - loc.getX();
			final long dy = player.getY() - loc.getY();
			if ((dx * dx) + (dy * dy) <= radiusSq)
				return true;

			final long lastDx = player.getLastX() - loc.getX();
			final long lastDy = player.getLastY() - loc.getY();
			if ((lastDx * lastDx) + (lastDy * lastDy) <= radiusSq)
				return true;
		}

		return false;
	}

	private static ArrayList<Location> getVoteZoneLocations(int zoneId)
	{
		switch (zoneId)
		{
			case 1: return _zone_1_Loc;
			case 2: return _zone_2_Loc;
			case 3: return _zone_3_Loc;
			case 4: return _zone_4_Loc;
			case 5: return _zone_5_Loc;
			case 6: return _zone_6_Loc;
			case 7: return _zone_7_Loc;
			default: return null;
		}
	}

	private static Location getRandomLocationForZone(int zoneId)
	{
		final ArrayList<Location> locs = getVoteZoneLocations(zoneId);
		if (locs == null || locs.isEmpty())
			return null;

		return locs.get(Rnd.get(0, locs.size() - 1));
	}

	private static boolean teleportToZone(Player player, int zoneId)
	{
		if (player == null || zoneId < 1)
			return false;

		final Location target = getRandomLocationForZone(zoneId);
		if (target == null)
		{
			_log.warning("[VoteZone] Missing teleport locations for zone " + zoneId + ".");
			return false;
		}

		final int randomRange = Math.max(0, Config.VOTEZONE_RANDOM_RANGE);
		final int targetX = target.getX() + Rnd.get(-randomRange, randomRange);
		final int targetY = target.getY() + Rnd.get(-randomRange, randomRange);

		player.teleToLocation(targetX, targetY, target.getZ(), 20);
		player.setLastCords(targetX, targetY, target.getZ());
		return true;
	}

	private static boolean shouldRelocateFakePlayer(FakePlayer fake, int previousZoneId)
	{
		if (fake == null || !fake.isOnline())
			return false;

		if (fake.isDead() || fake.isInOlympiadMode() || fake.isOlympiadProtection() || fake.getOlympiadGameId() != -1)
			return false;

		if (fake.isInArenaEvent() || fake.isFakeEvent() || fake.isFakeKTBEvent() || fake.isTour())
			return false;

		if (fake.isUnderControl() || fake.getParty() != null)
			return false;

		if (!fake.isFakePvp())
			return false;

		return wasInPreviousVoteZone(fake, previousZoneId) || fake.isInsideZone(ZoneId.CUSTOM) || fake.isInsideZone(ZoneId.PVP_CUSTOM);
	}

	private static boolean shouldRelocateRealPlayer(Player player, int previousZoneId)
	{
		if (player == null || player.isPhantom() || player.isInObserverMode())
			return false;

		if (player.isInOlympiadMode() || player.isOlympiadProtection() || player.isFestivalParticipant())
			return false;

		return wasInPreviousVoteZone(player, previousZoneId) || player.isInsideZone(ZoneId.CUSTOM) || player.isInsideZone(ZoneId.PVP_CUSTOM);
	}

	private static int getCurrentZoneId()
	{
		if (zone_1) return 1;
		if (zone_2) return 2;
		if (zone_3) return 3;
		if (zone_4) return 4;
		if (zone_5) return 5;
		if (zone_6) return 6;
		if (zone_7) return 7;
		return -1;
	}

	private static String getZoneName(int zoneId)
	{
		switch (zoneId)
		{
			case 1: return "Ketra";
			case 2: return "Primeval";
			case 3: return "Heine";
			case 4: return "Iris Lake";
			case 5: return "Alligator";
			case 6: return "Imperial";
			case 7: return "Whispers";
			default: return "Unknown";
		}
	}
	
	  public static void SelectZone()
	  {
		final int previousZoneId = getCurrentZoneId();
	    startzone_1 = false;
	    startzone_2 = false;
	    startzone_3 = false;
	    startzone_4 = false;
	    startzone_5 = false;
	    startzone_6 = false;
	    startzone_7 = false;
	    if ((VoteZoneCommands.getVote_1() >= Config.VOTE_PVPZONE_MIN_VOTE) || (VoteZoneCommands.getVote_2() >= Config.VOTE_PVPZONE_MIN_VOTE) || (VoteZoneCommands.getVote_3() >= Config.VOTE_PVPZONE_MIN_VOTE) || (VoteZoneCommands.getVote_4() >= Config.VOTE_PVPZONE_MIN_VOTE) || (VoteZoneCommands.getVote_5() >= Config.VOTE_PVPZONE_MIN_VOTE) || (VoteZoneCommands.getVote_6() >= Config.VOTE_PVPZONE_MIN_VOTE) || (VoteZoneCommands.getVote_7() >= Config.VOTE_PVPZONE_MIN_VOTE))
	    {
	      getRandomZone();
	      final int selectedZoneId = getCurrentZoneId();
	      final ArrayList<Location> selectedZoneLocs = getVoteZoneLocations(selectedZoneId);
	      _log.info("[VoteZone] Vote finished. Previous zone=" + previousZoneId + " (" + getZoneName(previousZoneId) + "), selected zone=" + selectedZoneId + " (" + getZoneName(selectedZoneId) + "), locs=" + ((selectedZoneLocs != null) ? selectedZoneLocs.size() : 0) + ", votes=[" + VoteZoneCommands.getVote_1() + "," + VoteZoneCommands.getVote_2() + "," + VoteZoneCommands.getVote_3() + "," + VoteZoneCommands.getVote_4() + "," + VoteZoneCommands.getVote_5() + "," + VoteZoneCommands.getVote_6() + "," + VoteZoneCommands.getVote_7() + "]");
	     if (empate)
	      {
	        _log.info("[VoteZone] Vote ended in a tie.");
	        empate = false;
	        for (Player player : World.getInstance().getPlayers())
	        {
	          if (!player.isInObserverMode()) {
	            VoteZoneCommands.ShowResult_init(player);
	          }
	          player.setVotePlayer(false);
	          
	          CreatureSay cs = new CreatureSay(0, 2, "VoteZone", "The vote ended with a tie..");
	          player.sendPacket(cs);
	        }
	        ThreadPool.schedule(new Runnable()
	        {
	          @Override
			public void run()
	          {
	            VoteZoneCommands.cleanVote_1(0);
	            VoteZoneCommands.cleanVote_2(0);
	            VoteZoneCommands.cleanVote_3(0);
	            VoteZoneCommands.cleanVote_4(0);
	            VoteZoneCommands.cleanVote_5(0);
	            VoteZoneCommands.cleanVote_6(0);
	            VoteZoneCommands.cleanVote_7(0);
	          }
	        }, 500L);
	        
	        ThreadPool.schedule(new Runnable()
	        {
	          @SuppressWarnings("resource")
			@Override
			public void run()
	          {
	            Connection con = null;
	            try
	            {
	              con = L2DatabaseFactory.getInstance().getConnection();
	              PreparedStatement stmt = con.prepareStatement("UPDATE ranking_votezone SET votes=? WHERE votes > 0");
	              stmt.setInt(1, 0);
	              stmt.execute();
	              stmt.close();
	              stmt = null;
	            }
	            catch (Exception e)
	            {
	              VoteZone._log.log(Level.SEVERE, "[Clean Votes]:  ", e);
	            }
	            finally
	            {
	              CloseUtil.close(con);
	            }
	            if (((VoteZone.selected_zone_1()) || (!Config.ENABLED_PVPZONE_KETRA)) && ((VoteZone.selected_zone_2()) || (!Config.ENABLED_PVPZONE_ILHA)) && ((VoteZone.selected_zone_3()) || (!Config.ENABLED_PVPZONE_HEINE)) && ((VoteZone.selected_zone_4()) || (!Config.ENABLED_PVPZONE_IRISLAKE)) && ((VoteZone.selected_zone_5()) || (!Config.ENABLED_PVPZONE_ALLIGATOR)) && ((VoteZone.selected_zone_6()) || (!Config.ENABLED_PVPZONE_IMPERIAL)) && ((VoteZone.selected_zone_7()) || (!Config.ENABLED_PVPZONE_WHISPERS))) {
	              try
	              {
	                con = L2DatabaseFactory.getInstance().getConnection();
	                PreparedStatement stmt = con.prepareStatement("UPDATE ranking_votezone SET active_zone=? WHERE active_zone > 0");
	                stmt.setInt(1, 0);
	                stmt.execute();
	                stmt.close();
	                stmt = null;
	              }
	              catch (Exception e)
	              {
	                VoteZone._log.log(Level.SEVERE, "[active_zone]:  ", e);
	              }
	              finally
	              {
	                CloseUtil.close(con);
	              }
	            }
	          }
	        }, 1000L);
	        
	        ThreadPool.schedule(new Runnable()
	        {
	          @Override
			public void run()
	          {
	            Announcement.AnnounceEvents("VoteZone: Vote for new PvpZone!");
	            Announcement.AnnounceEvents("VoteZone: Voting ends in 3 minute(s)!");
	            Announcement.AnnounceEvents("VoteZone: Command .votezone");
	            VoteZone.StartVoteZone();
	          }
	        }, 3000L);
	        
	        return;
	      }
	      if (selectedZoneId < 1)
	      {
	      	_log.warning("[VoteZone] Vote met minimum threshold but no active zone was selected.");
	      }
	      int relocatedRealPlayers = 0;
	      for (Player player : World.getInstance().getPlayers())
	      {
	        player.sendPacket(TutorialCloseHtml.STATIC_PACKET);
	        player.sendPacket(new PlaySound("ItemSound.quest_accept"));
	        final boolean shouldRelocateRealPlayer = shouldRelocateRealPlayer(player, previousZoneId);
	        if (!shouldRelocateRealPlayer)
	        {
	          if ((player.isVotePlayer()) && (!player._inEventTvT) && (!player.isAio()) && (!player.isAioEterno())) {
	            if ((player.isInArenaEvent()) || 
	              (player.isInStoreMode()) || 
	              (player.getKarma() > 0) || 
	              (player.isInOlympiadMode()) || 
	              (player.isInObserverMode()) || 
	              (player.isPhantom()) || 
	              (player.isOlympiadProtection()) || 
	              (player.isFestivalParticipant()) || 
	              ((player.isInsideZone(ZoneId.FLAG)) && (!shouldRelocateRealPlayer)) || 
	              (player.isInsideZone(ZoneId.RAID)) || 
	              (player.isInsideZone(ZoneId.RAID_NO_FLAG)) || 
	              (player.isInsideZone(ZoneId.SIEGE)) || 
	              (player.getClassId() == ClassId.BISHOP) || (player.getClassId() == ClassId.CARDINAL) || (player.getClassId() == ClassId.SHILLIEN_ELDER) || (player.getClassId() == ClassId.SHILLIEN_SAINT)) {}
	          }
	        }
	        else
	        {
	          if (teleportToZone(player, getCurrentZoneId()))
	          	relocatedRealPlayers++;
				
	          ThreadPool.schedule(new Runnable()
	          {
	            @Override
				public void run()
	            {
	              PvpFlagTaskManager.getInstance().add(player, System.currentTimeMillis() + 40000L);
	              player.broadcastUserInfo();
	            }
	          }, 3000L);
	        }
	        
	        CreatureSay cs = new CreatureSay(0, Config.ANNOUNCE_ID_EVENT, "VoteZone", "The pvp area was changed.");
	        player.sendPacket(cs);
	        CreatureSay cs1 = new CreatureSay(0, Config.ANNOUNCE_ID_EVENT, "VoteZone", "Next VoteZone: " + NewZoneVote.getInstance().getNextTime() + " GMT-3 .");
	        player.sendPacket(cs1);
	        if (!player.isInObserverMode()) {
	          VoteZoneCommands.ShowResult(player);
	        }
	        player.setVotePlayer(false);
	        
	        ThreadPool.schedule(new Runnable()
	        {
	          @Override
			public void run()
	          {
	            VoteZoneCommands.cleanVote_1(0);
	            VoteZoneCommands.cleanVote_2(0);
	            VoteZoneCommands.cleanVote_3(0);
	            VoteZoneCommands.cleanVote_4(0);
	            VoteZoneCommands.cleanVote_5(0);
	            VoteZoneCommands.cleanVote_6(0);
	            VoteZoneCommands.cleanVote_7(0);
	            if (((VoteZone.selected_zone_1()) || (!Config.ENABLED_PVPZONE_KETRA)) && ((VoteZone.selected_zone_2()) || (!Config.ENABLED_PVPZONE_ILHA)) && ((VoteZone.selected_zone_3()) || (!Config.ENABLED_PVPZONE_HEINE)) && ((VoteZone.selected_zone_4()) || (!Config.ENABLED_PVPZONE_IRISLAKE)) && ((VoteZone.selected_zone_5()) || (!Config.ENABLED_PVPZONE_ALLIGATOR)) && ((VoteZone.selected_zone_6()) || (!Config.ENABLED_PVPZONE_IMPERIAL)) && ((VoteZone.selected_zone_7()) || (!Config.ENABLED_PVPZONE_WHISPERS)))
	            {
	              VoteZone.selected_zone_1 = false;
	              VoteZone.selected_zone_2 = false;
	              VoteZone.selected_zone_3 = false;
	              VoteZone.selected_zone_4 = false;
	              VoteZone.selected_zone_5 = false;
	              VoteZone.selected_zone_6 = false;
	              VoteZone.selected_zone_7 = false;
	            }
	            }
	          }, 2000L);
	      }
	      _log.info("[VoteZone] Relocated real players: " + relocatedRealPlayers);
			ThreadPool.schedule(new Runnable()
			{
				@Override
				public void run()
				{
					relocateEligibleFakePlayersToActiveZone(previousZoneId);
					_log.info("[Fake Players]: VoteZone PvP active.");
				}
				
			}, 200);
	      ThreadPool.schedule(new Runnable()
	      {
	        @SuppressWarnings("resource")
			@Override
			public void run()
	        {
	          Connection con = null;
	          try
	          {
	            con = L2DatabaseFactory.getInstance().getConnection();
	            PreparedStatement stmt = con.prepareStatement("UPDATE ranking_votezone SET votes=? WHERE votes > 0");
	            stmt.setInt(1, 0);
	            stmt.execute();
	            stmt.close();
	            stmt = null;
	          }
	          catch (Exception e)
	          {
	            VoteZone._log.log(Level.SEVERE, "[Clean Votes]:  ", e);
	          }
	          finally
	          {
	            CloseUtil.close(con);
	          }
	          if (((VoteZone.selected_zone_1()) || (!Config.ENABLED_PVPZONE_KETRA)) && ((VoteZone.selected_zone_2()) || (!Config.ENABLED_PVPZONE_ILHA)) && ((VoteZone.selected_zone_3()) || (!Config.ENABLED_PVPZONE_HEINE)) && ((VoteZone.selected_zone_4()) || (!Config.ENABLED_PVPZONE_IRISLAKE)) && ((VoteZone.selected_zone_5()) || (!Config.ENABLED_PVPZONE_ALLIGATOR)) && ((VoteZone.selected_zone_6()) || (!Config.ENABLED_PVPZONE_IMPERIAL)) && ((VoteZone.selected_zone_7()) || (!Config.ENABLED_PVPZONE_WHISPERS))) {
	            try
	            {
	              con = L2DatabaseFactory.getInstance().getConnection();
	              PreparedStatement stmt = con.prepareStatement("UPDATE ranking_votezone SET active_zone=? WHERE active_zone > 0");
	              stmt.setInt(1, 0);
	              stmt.execute();
	              stmt.close();
	              stmt = null;
	            }
	            catch (Exception e)
	            {
	              VoteZone._log.log(Level.SEVERE, "[active_zone]:  ", e);
	            }
	            finally
	            {
	              CloseUtil.close(con);
	            }
	          }
	        }
	      }, 1000L);
	    }
	    else
	    {
	      Announcement.AnnounceEvents("Not enough votes for modify the PvpZone! Min Requested : " + Config.VOTE_PVPZONE_MIN_VOTE);
	      ThreadPool.schedule(new Runnable()
	      {
	        @Override
			public void run()
	        {
	          VoteZoneCommands.cleanVote_1(0);
	          VoteZoneCommands.cleanVote_2(0);
	          VoteZoneCommands.cleanVote_3(0);
	          VoteZoneCommands.cleanVote_4(0);
	          VoteZoneCommands.cleanVote_5(0);
	          VoteZoneCommands.cleanVote_6(0);
	          VoteZoneCommands.cleanVote_7(0);
	          if (((VoteZone.selected_zone_1()) || (!Config.ENABLED_PVPZONE_KETRA)) && ((VoteZone.selected_zone_2()) || (!Config.ENABLED_PVPZONE_ILHA)) && ((VoteZone.selected_zone_3()) || (!Config.ENABLED_PVPZONE_HEINE)) && ((VoteZone.selected_zone_4()) || (!Config.ENABLED_PVPZONE_IRISLAKE)) && ((VoteZone.selected_zone_5()) || (!Config.ENABLED_PVPZONE_ALLIGATOR)) && ((VoteZone.selected_zone_6()) || (!Config.ENABLED_PVPZONE_IMPERIAL)) && ((VoteZone.selected_zone_7()) || (!Config.ENABLED_PVPZONE_WHISPERS)))
	          {
	            VoteZone.selected_zone_1 = false;
	            VoteZone.selected_zone_2 = false;
	            VoteZone.selected_zone_3 = false;
	            VoteZone.selected_zone_4 = false;
	            VoteZone.selected_zone_5 = false;
	            VoteZone.selected_zone_6 = false;
	            VoteZone.selected_zone_7 = false;
	          }
	        }
	      }, 2000L);
	      
	      ThreadPool.schedule(new Runnable()
	      {
	        @SuppressWarnings("resource")
			@Override
			public void run()
	        {
	          Connection con = null;
	          try
	          {
	            con = L2DatabaseFactory.getInstance().getConnection();
	            PreparedStatement stmt = con.prepareStatement("UPDATE ranking_votezone SET votes=? WHERE votes > 0");
	            stmt.setInt(1, 0);
	            stmt.execute();
	            stmt.close();
	            stmt = null;
	          }
	          catch (Exception e)
	          {
	            VoteZone._log.log(Level.SEVERE, "[Clean Votes]:  ", e);
	          }
	          finally
	          {
	            CloseUtil.close(con);
	          }
	          if (((VoteZone.selected_zone_1()) || (!Config.ENABLED_PVPZONE_KETRA)) && ((VoteZone.selected_zone_2()) || (!Config.ENABLED_PVPZONE_ILHA)) && ((VoteZone.selected_zone_3()) || (!Config.ENABLED_PVPZONE_HEINE)) && ((VoteZone.selected_zone_4()) || (!Config.ENABLED_PVPZONE_IRISLAKE)) && ((VoteZone.selected_zone_5()) || (!Config.ENABLED_PVPZONE_ALLIGATOR)) && ((VoteZone.selected_zone_6()) || (!Config.ENABLED_PVPZONE_IMPERIAL)) && ((VoteZone.selected_zone_7()) || (!Config.ENABLED_PVPZONE_WHISPERS))) {
	            try
	            {
	              con = L2DatabaseFactory.getInstance().getConnection();
	              PreparedStatement stmt = con.prepareStatement("UPDATE ranking_votezone SET active_zone=? WHERE active_zone > 0");
	              stmt.setInt(1, 0);
	              stmt.execute();
	              stmt.close();
	              stmt = null;
	            }
	            catch (Exception e)
	            {
	              VoteZone._log.log(Level.SEVERE, "[active_zone]:  ", e);
	            }
	            finally
	            {
	              CloseUtil.close(con);
	            }
	          }
	        }
	      }, 1000L);
	      
	      Announcement.AnnounceEvents("Next VoteZone: " + NewZoneVote.getInstance().getNextTime() + " GMT-3 .");
	    }
	  }
	
	public static boolean is_zone_1()
	{
		return zone_1;
	}
	
	public static boolean is_zone_2()
	{
		return zone_2;
	}
	
	public static boolean is_zone_3()
	{
		return zone_3;
	}
	
	public static boolean is_zone_4()
	{
		return zone_4;
	}
	
	public static boolean is_zone_5()
	{
		return zone_5;
	}
	
	public static boolean is_zone_6()
	{
		return zone_6;
	}
	
	public static boolean is_zone_7()
	{
		return zone_7;
	}
	
	  public static boolean selected_zone_1() {
		    return selected_zone_1;
		  }
		  
		  public static boolean selected_zone_2() {
		    return selected_zone_2;
		  }
		  
		  public static boolean selected_zone_3() {
		    return selected_zone_3;
		  }
		  
		  public static boolean selected_zone_4() {
		    return selected_zone_4;
		  }
		  
		  public static boolean selected_zone_5() {
		    return selected_zone_5;
		  }
		  
		  public static boolean selected_zone_6() {
		    return selected_zone_6;
		  }
		  
		  public static boolean selected_zone_7() {
			    return selected_zone_7;
			  }
	
	@SuppressWarnings("resource")
	private static void LocsZone1()
	{
		_zone_1_Loc.clear();
		LineNumberReader localLineNumberReader = null;
		BufferedReader localBufferedReader = null;
		FileReader localFileReader = null;
		try
		{
			File localFile = new File("./config/custom/pvpzone/Ketra_locs.ini");
			if (!localFile.exists())
			{
				return;
			}
			localFileReader = new FileReader(localFile);
			localBufferedReader = new BufferedReader(localFileReader);
			localLineNumberReader = new LineNumberReader(localBufferedReader);
			String str;
			while ((str = localLineNumberReader.readLine()) != null)
			{
				if ((str.trim().length() != 0) && (!str.startsWith("#")))
				{
					String[] arrayOfString = str.split(",");
					_zone_1_Loc.add(new Location(Integer.parseInt(arrayOfString[0]), Integer.parseInt(arrayOfString[1]), Integer.parseInt(arrayOfString[2])));
				}
			}
			_zone_1_locsCount = _zone_1_Loc.size() - 1;
			return;
		}
		catch (Exception localException2)
		{
			localException2.printStackTrace();
		}
		finally
		{
			try
			{
				if (localFileReader != null)
				{
					localFileReader.close();
				}
				if (localBufferedReader != null)
				{
					localBufferedReader.close();
				}
				if (localLineNumberReader != null)
				{
					localLineNumberReader.close();
				}
			}
			catch (Exception localException5)
			{
			}
		}
	}
	
	@SuppressWarnings("resource")
	private static void LocsZone2()
	{
		_zone_2_Loc.clear();
		LineNumberReader localLineNumberReader = null;
		BufferedReader localBufferedReader = null;
		FileReader localFileReader = null;
		try
		{
			File localFile = new File("./config/custom/pvpzone/Primeval_locs.ini");
			if (!localFile.exists())
			{
				return;
			}
			localFileReader = new FileReader(localFile);
			localBufferedReader = new BufferedReader(localFileReader);
			localLineNumberReader = new LineNumberReader(localBufferedReader);
			String str;
			while ((str = localLineNumberReader.readLine()) != null)
			{
				if ((str.trim().length() != 0) && (!str.startsWith("#")))
				{
					String[] arrayOfString = str.split(",");
					_zone_2_Loc.add(new Location(Integer.parseInt(arrayOfString[0]), Integer.parseInt(arrayOfString[1]), Integer.parseInt(arrayOfString[2])));
				}
			}
			_zone_2_locsCount = _zone_2_Loc.size() - 1;
			return;
		}
		catch (Exception localException2)
		{
			localException2.printStackTrace();
		}
		finally
		{
			try
			{
				if (localFileReader != null)
				{
					localFileReader.close();
				}
				if (localBufferedReader != null)
				{
					localBufferedReader.close();
				}
				if (localLineNumberReader != null)
				{
					localLineNumberReader.close();
				}
			}
			catch (Exception localException5)
			{
			}
		}
	}
	
	@SuppressWarnings("resource")
	private static void LocsZone3()
	{
		_zone_3_Loc.clear();
		LineNumberReader localLineNumberReader = null;
		BufferedReader localBufferedReader = null;
		FileReader localFileReader = null;
		try
		{
			File localFile = new File("./config/custom/pvpzone/Heine_locs.ini");
			if (!localFile.exists())
			{
				return;
			}
			localFileReader = new FileReader(localFile);
			localBufferedReader = new BufferedReader(localFileReader);
			localLineNumberReader = new LineNumberReader(localBufferedReader);
			String str;
			while ((str = localLineNumberReader.readLine()) != null)
			{
				if ((str.trim().length() != 0) && (!str.startsWith("#")))
				{
					String[] arrayOfString = str.split(",");
					_zone_3_Loc.add(new Location(Integer.parseInt(arrayOfString[0]), Integer.parseInt(arrayOfString[1]), Integer.parseInt(arrayOfString[2])));
				}
			}
			_zone_3_locsCount = _zone_3_Loc.size() - 1;
			return;
		}
		catch (Exception localException2)
		{
			localException2.printStackTrace();
		}
		finally
		{
			try
			{
				if (localFileReader != null)
				{
					localFileReader.close();
				}
				if (localBufferedReader != null)
				{
					localBufferedReader.close();
				}
				if (localLineNumberReader != null)
				{
					localLineNumberReader.close();
				}
			}
			catch (Exception localException5)
			{
			}
		}
	}
	
	@SuppressWarnings("resource")
	private static void LocsZone4()
	{
		_zone_4_Loc.clear();
		LineNumberReader localLineNumberReader = null;
		BufferedReader localBufferedReader = null;
		FileReader localFileReader = null;
		try
		{
			File localFile = new File("./config/custom/pvpzone/IrisLake_locs.ini");
			if (!localFile.exists())
			{
				return;
			}
			localFileReader = new FileReader(localFile);
			localBufferedReader = new BufferedReader(localFileReader);
			localLineNumberReader = new LineNumberReader(localBufferedReader);
			String str;
			while ((str = localLineNumberReader.readLine()) != null)
			{
				if ((str.trim().length() != 0) && (!str.startsWith("#")))
				{
					String[] arrayOfString = str.split(",");
					_zone_4_Loc.add(new Location(Integer.parseInt(arrayOfString[0]), Integer.parseInt(arrayOfString[1]), Integer.parseInt(arrayOfString[2])));
				}
			}
			_zone_4_locsCount = _zone_4_Loc.size() - 1;
			return;
		}
		catch (Exception localException2)
		{
			localException2.printStackTrace();
		}
		finally
		{
			try
			{
				if (localFileReader != null)
				{
					localFileReader.close();
				}
				if (localBufferedReader != null)
				{
					localBufferedReader.close();
				}
				if (localLineNumberReader != null)
				{
					localLineNumberReader.close();
				}
			}
			catch (Exception localException5)
			{
			}
		}
	}
	
	@SuppressWarnings("resource")
	private static void LocsZone5()
	{
		_zone_5_Loc.clear();
		LineNumberReader localLineNumberReader = null;
		BufferedReader localBufferedReader = null;
		FileReader localFileReader = null;
		try
		{
			File localFile = new File("./config/custom/pvpzone/Alligator_locs.ini");
			if (!localFile.exists())
			{
				return;
			}
			localFileReader = new FileReader(localFile);
			localBufferedReader = new BufferedReader(localFileReader);
			localLineNumberReader = new LineNumberReader(localBufferedReader);
			String str;
			while ((str = localLineNumberReader.readLine()) != null)
			{
				if ((str.trim().length() != 0) && (!str.startsWith("#")))
				{
					String[] arrayOfString = str.split(",");
					_zone_5_Loc.add(new Location(Integer.parseInt(arrayOfString[0]), Integer.parseInt(arrayOfString[1]), Integer.parseInt(arrayOfString[2])));
				}
			}
			_zone_5_locsCount = _zone_5_Loc.size() - 1;
			return;
		}
		catch (Exception localException2)
		{
			localException2.printStackTrace();
		}
		finally
		{
			try
			{
				if (localFileReader != null)
				{
					localFileReader.close();
				}
				if (localBufferedReader != null)
				{
					localBufferedReader.close();
				}
				if (localLineNumberReader != null)
				{
					localLineNumberReader.close();
				}
			}
			catch (Exception localException5)
			{
			}
		}
	}
	
	@SuppressWarnings("resource")
	private static void LocsZone6()
	{
		_zone_6_Loc.clear();
		LineNumberReader localLineNumberReader = null;
		BufferedReader localBufferedReader = null;
		FileReader localFileReader = null;
		try
		{
			File localFile = new File("./config/custom/pvpzone/Imperial_locs.ini");
			if (!localFile.exists())
			{
				return;
			}
			localFileReader = new FileReader(localFile);
			localBufferedReader = new BufferedReader(localFileReader);
			localLineNumberReader = new LineNumberReader(localBufferedReader);
			String str;
			while ((str = localLineNumberReader.readLine()) != null)
			{
				if ((str.trim().length() != 0) && (!str.startsWith("#")))
				{
					String[] arrayOfString = str.split(",");
					_zone_6_Loc.add(new Location(Integer.parseInt(arrayOfString[0]), Integer.parseInt(arrayOfString[1]), Integer.parseInt(arrayOfString[2])));
				}
			}
			_zone_6_locsCount = _zone_6_Loc.size() - 1;
			return;
		}
		catch (Exception localException2)
		{
			localException2.printStackTrace();
		}
		finally
		{
			try
			{
				if (localFileReader != null)
				{
					localFileReader.close();
				}
				if (localBufferedReader != null)
				{
					localBufferedReader.close();
				}
				if (localLineNumberReader != null)
				{
					localLineNumberReader.close();
				}
			}
			catch (Exception localException5)
			{
			}
		}
	}
	
	@SuppressWarnings("resource")
	private static void LocsZone7()
	{
		_zone_7_Loc.clear();
		LineNumberReader localLineNumberReader = null;
		BufferedReader localBufferedReader = null;
		FileReader localFileReader = null;
		try
		{
			File localFile = new File("./config/custom/pvpzone/Whispers_locs.ini");
			if (!localFile.exists())
			{
				return;
			}
			localFileReader = new FileReader(localFile);
			localBufferedReader = new BufferedReader(localFileReader);
			localLineNumberReader = new LineNumberReader(localBufferedReader);
			String str;
			while ((str = localLineNumberReader.readLine()) != null)
			{
				if ((str.trim().length() != 0) && (!str.startsWith("#")))
				{
					String[] arrayOfString = str.split(",");
					_zone_7_Loc.add(new Location(Integer.parseInt(arrayOfString[0]), Integer.parseInt(arrayOfString[1]), Integer.parseInt(arrayOfString[2])));
				}
			}
			_zone_7_locsCount = _zone_7_Loc.size() - 1;
			return;
		}
		catch (Exception localException2)
		{
			localException2.printStackTrace();
		}
		finally
		{
			try
			{
				if (localFileReader != null)
				{
					localFileReader.close();
				}
				if (localBufferedReader != null)
				{
					localBufferedReader.close();
				}
				if (localLineNumberReader != null)
				{
					localLineNumberReader.close();
				}
			}
			catch (Exception localException5)
			{
			}
		}
	}
	
	
	public void getInitRandomZone()
	{
		if (Config.PVPZONE_INIT == 1)
		{
			zone_1 = true;
			startzone_1 = true;
		}
		else if (Config.PVPZONE_INIT == 2)
		{
			zone_2 = true;
			startzone_2 = true;
		}
		else if (Config.PVPZONE_INIT == 3)
		{
			zone_3 = true;
			startzone_3 = true;
		}
		else if (Config.PVPZONE_INIT == 4)
		{
			zone_4 = true;
			startzone_4 = true;
		}
		else if (Config.PVPZONE_INIT == 5)
		{
			zone_5 = true;
			startzone_5 = true;
		}
		else if (Config.PVPZONE_INIT == 6)
		{
			zone_6 = true;
			startzone_6 = true;
		}
		else if (Config.PVPZONE_INIT == 7)
		{
			zone_7 = true;
			startzone_7 = true;
		}
		else if (Config.PVPZONE_INIT < 1 || Config.PVPZONE_INIT > 7)
		{
			zone_2 = true;
			startzone_2 = true;
		}
		
	}
	
	  public static void getRandomZone() {
		    if (VoteZoneCommands.getVote_1() > VoteZoneCommands.getVote_2() && VoteZoneCommands.getVote_1() > VoteZoneCommands.getVote_3() && VoteZoneCommands.getVote_1() > VoteZoneCommands.getVote_4() && VoteZoneCommands.getVote_1() > VoteZoneCommands.getVote_5() && VoteZoneCommands.getVote_1() > VoteZoneCommands.getVote_6() && VoteZoneCommands.getVote_1() > VoteZoneCommands.getVote_7()) {
		      if (VoteZoneCommands.getVote_1() >= Config.VOTE_PVPZONE_MIN_VOTE) {
		        zone_1 = true;
		        zone_2 = false;
		        zone_3 = false;
		        zone_4 = false;
		        zone_5 = false;
		        zone_6 = false;
		        zone_7 = false;
		        selected_zone_1 = true;
		        System.out.println("ZoneRandom: Select Zone (Ketra Orc)");
		        Connection con = null;
		        try {
		          con = L2DatabaseFactory.getInstance().getConnection();
		          PreparedStatement stmt = con.prepareStatement("UPDATE ranking_votezone SET active_zone=? WHERE zone_id=?");
		          stmt.setInt(1, 1);
		          stmt.setInt(2, 1);
		          stmt.execute();
		          stmt.close();
		          stmt = null;
		        } catch (Exception e) {
		          _log.log(Level.SEVERE, "ADD Active Zone:  ", e);
		        } finally {
		          CloseUtil.close(con);
		        } 
		      } 
		    } else if (VoteZoneCommands.getVote_2() > VoteZoneCommands.getVote_1() && VoteZoneCommands.getVote_2() > VoteZoneCommands.getVote_3() && VoteZoneCommands.getVote_2() > VoteZoneCommands.getVote_4() && VoteZoneCommands.getVote_2() > VoteZoneCommands.getVote_5() && VoteZoneCommands.getVote_2() > VoteZoneCommands.getVote_6() && VoteZoneCommands.getVote_2() > VoteZoneCommands.getVote_7()) {
		      if (VoteZoneCommands.getVote_2() >= Config.VOTE_PVPZONE_MIN_VOTE) {
		        zone_1 = false;
		        zone_2 = true;
		        zone_3 = false;
		        zone_4 = false;
		        zone_5 = false;
		        zone_6 = false;
		        zone_7 = false;
		        selected_zone_2 = true;
		        System.out.println("ZoneRandom: Select Zone (ILHA)");
		        Connection con = null;
		        try {
		          con = L2DatabaseFactory.getInstance().getConnection();
		          PreparedStatement stmt = con.prepareStatement("UPDATE ranking_votezone SET active_zone=? WHERE zone_id=?");
		          stmt.setInt(1, 1);
		          stmt.setInt(2, 2);
		          stmt.execute();
		          stmt.close();
		          stmt = null;
		        } catch (Exception e) {
		          _log.log(Level.SEVERE, "ADD Active Zone:  ", e);
		        } finally {
		          CloseUtil.close(con);
		        } 
		      } 
		    } else if (VoteZoneCommands.getVote_3() > VoteZoneCommands.getVote_1() && VoteZoneCommands.getVote_3() > VoteZoneCommands.getVote_2() && VoteZoneCommands.getVote_3() > VoteZoneCommands.getVote_4() && VoteZoneCommands.getVote_3() > VoteZoneCommands.getVote_5() && VoteZoneCommands.getVote_3() > VoteZoneCommands.getVote_6() && VoteZoneCommands.getVote_3() > VoteZoneCommands.getVote_7()) {
		      if (VoteZoneCommands.getVote_3() >= Config.VOTE_PVPZONE_MIN_VOTE) {
		        zone_1 = false;
		        zone_2 = false;
		        zone_3 = true;
		        zone_4 = false;
		        zone_5 = false;
		        zone_6 = false;
		        zone_7 = false;
		        selected_zone_3 = true;
		        System.out.println("ZoneRandom: Select Zone (HEINE)");
		        Connection con = null;
		        try {
		          con = L2DatabaseFactory.getInstance().getConnection();
		          PreparedStatement stmt = con.prepareStatement("UPDATE ranking_votezone SET active_zone=? WHERE zone_id=?");
		          stmt.setInt(1, 1);
		          stmt.setInt(2, 3);
		          stmt.execute();
		          stmt.close();
		          stmt = null;
		        } catch (Exception e) {
		          _log.log(Level.SEVERE, "ADD Active Zone:  ", e);
		        } finally {
		          CloseUtil.close(con);
		        } 
		      } 
		    } else if (VoteZoneCommands.getVote_4() > VoteZoneCommands.getVote_1() && VoteZoneCommands.getVote_4() > VoteZoneCommands.getVote_2() && VoteZoneCommands.getVote_4() > VoteZoneCommands.getVote_3() && VoteZoneCommands.getVote_4() > VoteZoneCommands.getVote_5() && VoteZoneCommands.getVote_4() > VoteZoneCommands.getVote_6() && VoteZoneCommands.getVote_4() > VoteZoneCommands.getVote_7()) {
		      if (VoteZoneCommands.getVote_4() >= Config.VOTE_PVPZONE_MIN_VOTE) {
		        zone_1 = false;
		        zone_2 = false;
		        zone_3 = false;
		        zone_4 = true;
		        zone_5 = false;
		        zone_6 = false;
		        zone_7 = false;
		        selected_zone_4 = true;
		        System.out.println("ZoneRandom: Select Zone (Iris Lake)");
		        Connection con = null;
		        try {
		          con = L2DatabaseFactory.getInstance().getConnection();
		          PreparedStatement stmt = con.prepareStatement("UPDATE ranking_votezone SET active_zone=? WHERE zone_id=?");
		          stmt.setInt(1, 1);
		          stmt.setInt(2, 4);
		          stmt.execute();
		          stmt.close();
		          stmt = null;
		        } catch (Exception e) {
		          _log.log(Level.SEVERE, "ADD Active Zone:  ", e);
		        } finally {
		          CloseUtil.close(con);
		        } 
		      } 
		    } else if (VoteZoneCommands.getVote_5() > VoteZoneCommands.getVote_1() && VoteZoneCommands.getVote_5() > VoteZoneCommands.getVote_2() && VoteZoneCommands.getVote_5() > VoteZoneCommands.getVote_3() && VoteZoneCommands.getVote_5() > VoteZoneCommands.getVote_4() && VoteZoneCommands.getVote_5() > VoteZoneCommands.getVote_6() && VoteZoneCommands.getVote_5() > VoteZoneCommands.getVote_7()) {
		      if (VoteZoneCommands.getVote_5() >= Config.VOTE_PVPZONE_MIN_VOTE) {
		        zone_1 = false;
		        zone_2 = false;
		        zone_3 = false;
		        zone_4 = false;
		        zone_5 = true;
		        zone_6 = false;
		        zone_7 = false;
		        selected_zone_5 = true;
		        System.out.println("ZoneRandom: Select Zone (Alligator Island)");
		        Connection con = null;
		        try {
		          con = L2DatabaseFactory.getInstance().getConnection();
		          PreparedStatement stmt = con.prepareStatement("UPDATE ranking_votezone SET active_zone=? WHERE zone_id=?");
		          stmt.setInt(1, 1);
		          stmt.setInt(2, 5);
		          stmt.execute();
		          stmt.close();
		          stmt = null;
		        } catch (Exception e) {
		          _log.log(Level.SEVERE, "ADD Active Zone:  ", e);
		        } finally {
		          CloseUtil.close(con);
		        } 
		      } 
		    } else if (VoteZoneCommands.getVote_6() > VoteZoneCommands.getVote_1() && VoteZoneCommands.getVote_6() > VoteZoneCommands.getVote_2() && VoteZoneCommands.getVote_6() > VoteZoneCommands.getVote_3() && VoteZoneCommands.getVote_6() > VoteZoneCommands.getVote_4() && VoteZoneCommands.getVote_6() > VoteZoneCommands.getVote_5() && VoteZoneCommands.getVote_6() > VoteZoneCommands.getVote_7()) {
		      if (VoteZoneCommands.getVote_6() >= Config.VOTE_PVPZONE_MIN_VOTE) {
		        zone_1 = false;
		        zone_2 = false;
		        zone_3 = false;
		        zone_4 = false;
		        zone_5 = false;
		        zone_6 = true;
		        zone_7 = false;
		        selected_zone_6 = true;
		        System.out.println("ZoneRandom: Select Zone (Imperial Tomb)");
		        Connection con = null;
		        try {
		          con = L2DatabaseFactory.getInstance().getConnection();
		          PreparedStatement stmt = con.prepareStatement("UPDATE ranking_votezone SET active_zone=? WHERE zone_id=?");
		          stmt.setInt(1, 1);
		          stmt.setInt(2, 6);
		          stmt.execute();
		          stmt.close();
		          stmt = null;
		        } catch (Exception e) {
		          _log.log(Level.SEVERE, "ADD Active Zone:  ", e);
		        } finally {
		          CloseUtil.close(con);
		        } 
		      } 
		    }
		    else if (VoteZoneCommands.getVote_7() > VoteZoneCommands.getVote_1() && VoteZoneCommands.getVote_7() > VoteZoneCommands.getVote_2() && VoteZoneCommands.getVote_7() > VoteZoneCommands.getVote_3() && VoteZoneCommands.getVote_7() > VoteZoneCommands.getVote_4() && VoteZoneCommands.getVote_7() > VoteZoneCommands.getVote_5() && VoteZoneCommands.getVote_7() > VoteZoneCommands.getVote_6()) {
			      if (VoteZoneCommands.getVote_7() >= Config.VOTE_PVPZONE_MIN_VOTE) {
			        zone_1 = false;
			        zone_2 = false;
			        zone_3 = false;
			        zone_4 = false;
			        zone_5 = false;
			        zone_6 = false;
					zone_7 = true;
			        selected_zone_7 = true;
			        System.out.println("ZoneRandom: Select Zone (Field of Whispers)");
			        Connection con = null;
			        try {
			          con = L2DatabaseFactory.getInstance().getConnection();
			          PreparedStatement stmt = con.prepareStatement("UPDATE ranking_votezone SET active_zone=? WHERE zone_id=?");
			          stmt.setInt(1, 1);
			          stmt.setInt(2, 7);
			          stmt.execute();
			          stmt.close();
			          stmt = null;
			        } catch (Exception e) {
			          _log.log(Level.SEVERE, "ADD Active Zone:  ", e);
			        } finally {
			          CloseUtil.close(con);
			        } 
			      } 
			    }else if (VoteZoneCommands.getVote_1() >= Config.VOTE_PVPZONE_MIN_VOTE || VoteZoneCommands.getVote_2() >= Config.VOTE_PVPZONE_MIN_VOTE || VoteZoneCommands.getVote_3() >= Config.VOTE_PVPZONE_MIN_VOTE || VoteZoneCommands.getVote_4() >= Config.VOTE_PVPZONE_MIN_VOTE || VoteZoneCommands.getVote_5() >= Config.VOTE_PVPZONE_MIN_VOTE || VoteZoneCommands.getVote_6() >= Config.VOTE_PVPZONE_MIN_VOTE || VoteZoneCommands.getVote_7() >= Config.VOTE_PVPZONE_MIN_VOTE) {
		      empate = true;
		    } 
		  }
		  
		  public static void StartVoteZone() {
		    ThreadPool.schedule(new Runnable() {
		          @Override
				public void run() {
		            NewZoneVote._started = true;
		            NewZoneVote._vote = true;
		            for (Player player : World.getInstance().getPlayers()) {
		              if (player != null && player.isOnline() && !player.isInObserverMode())
		                VoteZoneCommands.ShowHtml(player); 
		            } 
		            NewZoneVote.waiter(180000L);
		          }
		        },  1L);
		  }
	
}
