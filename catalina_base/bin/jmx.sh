# a script to output the jmx port for the current server
# used in 'setenv.sh'
# but it can also be used by administrators (using oc rsh) to easily find out the needed ports.

# JMX
if [[ -z "$JMX_PORT" ]]; then
   JMX_PORT=3000
fi
if [ -r /var/run/secrets/kubernetes.io/serviceaccount/namespace ]; then
  POD_NAMESPACE=$(< /var/run/secrets/kubernetes.io/serviceaccount/namespace)
else
  POD_NAMESPACE="no kubernetes"
fi
# Since it is hard, if not impossible, to tunnel jmx to different ports on localhost, it is handier if different environment have different port numbers
if [[ "$POD_NAMESPACE" == *acc ]]; then
  JMX_PORT=$((JMX_PORT + 100))
fi
if [[ "$POD_NAMESPACE" == *test ]]; then
  JMX_PORT=$((JMX_PORT + 200))
fi

POD_NAME=${POD_NAME:-$(hostname)}
POD_NUMBER=${POD_NAME##*-}
# outside kubernetes (e.g. plain docker, where the hostname is the container id) there may be no pod number
if ! [[ "$POD_NUMBER" =~ ^[0-9]+$ ]]; then
  POD_NUMBER=0
fi
JMX_PORT=$((JMX_PORT + POD_NUMBER))
echo $JMX_PORT
