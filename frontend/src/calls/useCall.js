import { useCallback, useEffect, useRef, useState } from 'react';
import { api } from '../api/client';

/**
 * Whether this browser can make voice calls.
 *
 * @returns {boolean} True if WebRTC, WebSockets and microphone access all exist.
 */
export function callsSupported() {
  return typeof window !== 'undefined' && 'RTCPeerConnection' in window && 'WebSocket' in window
    && Boolean(navigator.mediaDevices?.getUserMedia);
}

/**
 * The voice call for a running session. The audio goes straight between the two browsers (WebRTC);
 * the server's /ws/calls socket only passes the setup messages between them. The talker starts the
 * call; if either side reloads, the server says "ready" again and the call is set up afresh.
 *
 * Statuses: 'unsupported' (this browser can't), 'connecting' (setting up), 'waiting' (the other
 * person's screen isn't open yet), 'connected', 'reconnecting', 'idle' (not in a running session).
 *
 * @param {number | null} sessionId - The running session, or null when there's no call to make.
 * @returns {{status: string, micProblem: '' | 'blocked' | 'missing', muted: boolean, otherMuted: boolean,
 *   toggleMute: () => void, audioRef: import('react').RefObject<HTMLAudioElement>}} The call's state, a
 *   way to mute, and a ref for the audio element that plays the other person.
 */
export function useCall(sessionId) {
  const supported = callsSupported();
  const [state, setState] = useState({ status: 'connecting', micProblem: '', otherMuted: false });
  const [muted, setMuted] = useState(false);
  const audioRef = useRef(null);
  const localRef = useRef(null);
  const socketRef = useRef(null);

  useEffect(() => {
    if (!sessionId || !supported) return undefined;
    let closed = false;
    let pc = null;
    let ws = null;
    let retry = null;
    let iceServers = [];
    let pendingIce = [];

    /**
     * Updates part of the call's state, unless the call is over.
     *
     * @param {object} changes - The fields to change.
     */
    const update = (changes) => {
      if (!closed) setState((s) => ({ ...s, ...changes }));
    };

    /**
     * Sends a setup message to the other browser through the server.
     *
     * @param {object} message - The message; must have a `type`.
     */
    const send = (message) => {
      if (ws?.readyState === WebSocket.OPEN) ws.send(JSON.stringify(message));
    };

    /** Starts a fresh browser-to-browser connection, with the microphone if there is one. */
    const newPeer = () => {
      pc?.close();
      pendingIce = [];
      pc = new RTCPeerConnection({ iceServers });
      const local = localRef.current;
      if (local) local.getTracks().forEach((track) => pc.addTrack(track, local));
      else pc.addTransceiver('audio', { direction: 'recvonly' });
      pc.ontrack = (e) => {
        const audio = audioRef.current;
        if (audio) {
          audio.srcObject = e.streams[0] ?? new MediaStream([e.track]);
          audio.play?.().catch(() => {});
        }
      };
      pc.onicecandidate = (e) => {
        if (e.candidate) send({ type: 'ice', candidate: e.candidate });
      };
      pc.onconnectionstatechange = () => {
        const s = pc?.connectionState;
        if (s === 'connected') update({ status: 'connected' });
        else if (s === 'disconnected' || s === 'failed') update({ status: 'reconnecting' });
      };
    };

    /**
     * Adds connection details that arrived before the other side's description.
     *
     * @returns {Promise<void>} Resolves once added.
     */
    const flushIce = async () => {
      const waiting = pendingIce;
      pendingIce = [];
      for (const candidate of waiting) await pc.addIceCandidate(candidate).catch(() => {});
    };

    /**
     * Handles one message from the server or the other browser.
     *
     * @param {MessageEvent} event - The message.
     * @returns {Promise<void>} Resolves once handled.
     */
    const onMessage = async (event) => {
      let msg;
      try {
        msg = JSON.parse(event.data);
      } catch {
        return;
      }
      try {
        if (msg.type === 'ready') {
          newPeer();
          update({ status: 'connecting' });
          if (msg.initiator) {
            await pc.setLocalDescription(await pc.createOffer());
            send({ type: 'offer', sdp: pc.localDescription });
          }
        } else if (msg.type === 'offer') {
          if (!pc) newPeer();
          await pc.setRemoteDescription(msg.sdp);
          await flushIce();
          await pc.setLocalDescription(await pc.createAnswer());
          send({ type: 'answer', sdp: pc.localDescription });
        } else if (msg.type === 'answer' && pc) {
          await pc.setRemoteDescription(msg.sdp);
          await flushIce();
        } else if (msg.type === 'ice') {
          if (pc?.remoteDescription) await pc.addIceCandidate(msg.candidate).catch(() => {});
          else pendingIce.push(msg.candidate);
        } else if (msg.type === 'mute') {
          update({ otherMuted: Boolean(msg.muted) });
        } else if (msg.type === 'peer-left') {
          pc?.close();
          pc = null;
          update({ status: 'waiting', otherMuted: false });
        }
      } catch {
        update({ status: 'reconnecting' });
      }
    };

    /** Opens the setup socket; if it drops, tries again every couple of seconds. */
    const connect = () => {
      const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
      ws = new WebSocket(`${protocol}//${window.location.host}/ws/calls?session=${sessionId}`);
      socketRef.current = ws;
      ws.onopen = () => update({ status: 'waiting' });
      ws.onmessage = onMessage;
      ws.onclose = () => {
        if (closed) return;
        update({ status: 'reconnecting' });
        retry = setTimeout(connect, 2000);
      };
    };

    /**
     * Gets the microphone and the server's call settings, then connects.
     *
     * @returns {Promise<void>} Resolves once connecting.
     */
    const start = async () => {
      try {
        ({ iceServers } = await api.get('/api/config'));
      } catch {
        iceServers = [];
      }
      try {
        localRef.current = await navigator.mediaDevices.getUserMedia({
          audio: { echoCancellation: true, noiseSuppression: true, autoGainControl: true },
        });
        update({ micProblem: '' });
      } catch (err) {
        // Still connect, to hear the other person; say what's wrong with the microphone.
        localRef.current = null;
        update({ micProblem: err?.name === 'NotAllowedError' ? 'blocked' : 'missing' });
      }
      if (!closed) connect();
    };

    start();
    return () => {
      closed = true;
      clearTimeout(retry);
      if (ws) {
        ws.onclose = null;
        ws.close();
      }
      socketRef.current = null;
      pc?.close();
      localRef.current?.getTracks().forEach((track) => track.stop());
      localRef.current = null;
    };
  }, [sessionId, supported]);

  /** Mutes or unmutes the microphone, and tells the other person. */
  const toggleMute = useCallback(() => {
    setMuted((was) => {
      const next = !was;
      localRef.current?.getAudioTracks().forEach((track) => {
        track.enabled = !next;
      });
      const ws = socketRef.current;
      if (ws?.readyState === WebSocket.OPEN) ws.send(JSON.stringify({ type: 'mute', muted: next }));
      return next;
    });
  }, []);

  if (!sessionId) return { ...state, status: 'idle', muted, toggleMute, audioRef };
  if (!supported) return { ...state, status: 'unsupported', muted, toggleMute, audioRef };
  return { ...state, muted, toggleMute, audioRef };
}
