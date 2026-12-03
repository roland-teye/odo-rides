sealed interface Trip permits StandardTrip, PoolTrip {

    String driverId();

    String tripId();

    long fare();
}