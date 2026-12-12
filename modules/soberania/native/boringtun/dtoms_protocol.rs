// SPDX-License-Identifier: CC0-1.0
// Offline tests using the public BoringTun API. No real key, socket, TUN or server.
use boringtun::noise::{Tunn, TunnResult};
use boringtun::x25519::{PublicKey, StaticSecret};
fn network(r: TunnResult<'_>) -> Vec<u8> {
    match r { TunnResult::WriteToNetwork(p) => p.to_vec(), _ => panic!("expected encrypted network datagram") }
}
fn pair(psk_a: Option<[u8;32]>, psk_b: Option<[u8;32]>) -> (Tunn,Tunn) {
    let a = StaticSecret::from([17u8;32]);
    let b = StaticSecret::from([42u8;32]);
    let ap = PublicKey::from(&a);
    let bp = PublicKey::from(&b);
    (Tunn::new(a,bp,psk_a,None,1,None), Tunn::new(b,ap,psk_b,None,2,None))
}
fn handshake(a: &mut Tunn,b: &mut Tunn) {
    let mut buf = [0u8;2048];
    let init = network(a.format_handshake_initiation(&mut buf,false));
    let response = network(b.decapsulate(None,&init,&mut buf));
    let keepalive = network(a.decapsulate(None,&response,&mut buf));
    assert!(matches!(b.decapsulate(None,&keepalive,&mut buf),TunnResult::Done));
}
fn packet(v6: bool) -> Vec<u8> {
    let mut p = Vec::new();
    let payload = [0x11,0x22,0x33,0x44];
    if v6 {
        let a = [0x20,0x01,0x0d,0xb8,0,0,0,0,0,0,0,0,0,0,0,1];
        let b = [0x20,0x01,0x0d,0xb8,0,0,0,0,0,0,0,0,0,0,0,2];
        etherparse::PacketBuilder::ipv6(a,b,64).udp(1000,2000).write(&mut p,&payload).unwrap();
    } else {
        etherparse::PacketBuilder::ipv4([192,0,2,1],[192,0,2,2],64).udp(1000,2000).write(&mut p,&payload).unwrap();
    }
    p
}
#[test]
fn authenticated_roundtrip_v4_v6_and_replay() {
    let (mut a,mut b)=pair(Some([55;32]),Some([55;32]));
    handshake(&mut a,&mut b);
    let mut buf=[0u8;2048];
    for v6 in [false,true] {
        let p=packet(v6);
        let enc=network(a.encapsulate(&p,&mut buf));
        let mut bad=enc.clone();
        let last=bad.len()-1;
        bad[last]^=1;
        assert!(matches!(b.decapsulate(None,&bad,&mut buf),TunnResult::Err(_)));
        match b.decapsulate(None,&enc,&mut buf) {
            TunnResult::WriteToTunnelV4(data,_) if !v6 => assert_eq!(&*data,p.as_slice()),
            TunnResult::WriteToTunnelV6(data,_) if v6 => assert_eq!(&*data,p.as_slice()),
            _ => panic!("expected authenticated IP packet")
        }
        assert!(!matches!(b.decapsulate(None,&enc,&mut buf),TunnResult::WriteToTunnelV4(..)|TunnResult::WriteToTunnelV6(..)));
    }
}
#[test]
fn mismatched_psk_does_not_complete_handshake() {
    let (mut a,mut b)=pair(Some([55;32]),Some([56;32]));
    let mut buf=[0u8;2048];
    let init=network(a.format_handshake_initiation(&mut buf,false));
    let response=network(b.decapsulate(None,&init,&mut buf));
    assert!(matches!(a.decapsulate(None,&response,&mut buf),TunnResult::Err(_)));
}
